#include "esp_camera.h"
#include <WiFi.h>
#include <Preferences.h>
#include <WebServer.h>
#include "esp_sleep.h"
#include "esp_system.h"
#include "esp_mac.h"
#include "esp_ble_gap_api.h"
#include <atomic>

// Bluetooth additions
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>

#include "board_config.h"

// Bluetooth UUIDs
#define SERVICE_UUID "12345678-1234-1234-1234-1234567890ab"
#define COMMAND_UUID "12345678-1234-1234-1234-1234567890ac"
#define STATUS_UUID  "12345678-1234-1234-1234-1234567890ae"

// No hardcoded WiFi credentials
String ssid = "";
String password = "";

BLECharacteristic *statusChar = nullptr;

bool serversStarted = false;
bool cameraReady = false;
bool batterySaver = false;
String glassesName;
String deviceId;
std::atomic<unsigned long> idleMinutes{15};
std::atomic<unsigned long> lastActivity{0};
void markActivity() { lastActivity.store(millis()); }
const char *monologueDeviceId() { return deviceId.c_str(); }
void setAdvertisedName() {
  BLEAdvertisementData scanResponse;
  scanResponse.setName(glassesName.c_str());
  BLEDevice::getAdvertising()->setScanResponseData(scanResponse);
  esp_ble_gap_set_device_name(glassesName.c_str());
}
Preferences powerPrefs;
bool powerPrefsReady = false;
unsigned long cameraRetryAt = 0;
bool wifiRequested = false;
bool wifiConnecting = false;
bool sleepRequested = false;
bool phoneConnected = false;
bool restartAdvertising = false;

unsigned long wifiStartTime = 0;

void startCameraServer();
void setupLedFlash();

WebServer sleepServer(82);
framesize_t maxCaptureSize = FRAMESIZE_QVGA;

// ===========================
// Bluetooth status
// ===========================

void sendStatus(String message) {
  Serial.println(message);

  if (statusChar != nullptr) {
    statusChar->setValue(message.c_str());

    if (phoneConnected) {
      statusChar->notify();
    }
  }
}

void reportWiFi() {
  if (WiFi.status() == WL_CONNECTED) {

    String ip = WiFi.localIP().toString();

    sendStatus("WIFI_IP:" + ip);

    delay(100);

    sendStatus(
      "WIFI_CONNECTED:http://" + ip + "/capture"
    );

  } else if (wifiConnecting) {

    sendStatus("WIFI_CONNECTING");

  } else if (ssid.isEmpty()) {

    sendStatus("WIFI_NOT_SET");

  } else {

    sendStatus("WIFI_SAVED_NOT_CONNECTED");
  }
}

// ===========================
// Bluetooth callbacks
// ===========================

class ServerCallbacks : public BLEServerCallbacks {
  void onConnect(BLEServer *server) override {
    phoneConnected = true;
    markActivity();
  }

  void onDisconnect(BLEServer *server) override {
    phoneConnected = false;
    restartAdvertising = true;
  }
};

class CommandCallbacks : public BLECharacteristicCallbacks {
  void onWrite(BLECharacteristic *characteristic) override {

    String command = String(
      characteristic->getValue().c_str()
    );

    markActivity();
    if (command.startsWith("NAME:")) {
      String name = command.substring(5);
      name.trim();
      if (!name.length() || name.length() > 24 || !powerPrefsReady ||
          !powerPrefs.putString("name", name)) {
        sendStatus("NAME_FAILED");
        return;
      }
      glassesName = name;
      sendStatus("NAME_OK");
    } else if (command.startsWith("IDLE:")) {
      String value = command.substring(5);
      unsigned long minutes = value.toInt();
      if (value != String(minutes) || (minutes != 0 && minutes != 5 && minutes != 15 && minutes != 30 && minutes != 60)) {
        sendStatus("IDLE_FAILED");
        return;
      }
      idleMinutes = minutes;
      if (powerPrefsReady) powerPrefs.putULong("idle", minutes);
      sendStatus("IDLE_OK");
    } else if (command.startsWith("SET_WIFI:")) {

      int separator = command.indexOf('|', 9);

      if (separator < 0) {
        sendStatus("WIFI_FAILED");
        return;
      }

      if (wifiRequested || wifiConnecting) {
        sendStatus("WIFI_CONNECTING");
        return;
      }

      ssid = command.substring(9, separator);
      password = command.substring(separator + 1);

      if (ssid.isEmpty()) {
        sendStatus("WIFI_FAILED");
        return;
      }

      Serial.println("WiFi credentials received");

      // Save only successfully connected networks in checkWiFi().
      sendStatus("WIFI_SAVED");

      wifiRequested = true;

    } else if (command == "CONNECT_WIFI") {

      if (!wifiConnecting) {
        wifiRequested = true;
      }

    } else if (command == "WIFI_STATUS") {

      reportWiFi();

    } else if (command == "PING") {

      sendStatus("PONG");

    } else if (command == "SLEEP") {

      sleepRequested = true;
    }
  }
};

// ===========================
// Initialise Bluetooth
// ===========================

void startBluetooth() {

  Serial.println("Starting Bluetooth...");

  BLEDevice::init(glassesName.c_str());
  deviceId = BLEDevice::getAddress().toString().c_str();
  deviceId.toUpperCase();

  BLEDevice::setMTU(185);

  BLEServer *server = BLEDevice::createServer();

  server->setCallbacks(new ServerCallbacks());

  BLEService *service = server->createService(
    SERVICE_UUID
  );

  BLECharacteristic *commandChar =
    service->createCharacteristic(
      COMMAND_UUID,
      BLECharacteristic::PROPERTY_WRITE |
      BLECharacteristic::PROPERTY_WRITE_NR
    );

  commandChar->setCallbacks(
    new CommandCallbacks()
  );

  statusChar = service->createCharacteristic(
    STATUS_UUID,
    BLECharacteristic::PROPERTY_READ |
    BLECharacteristic::PROPERTY_NOTIFY
  );

  statusChar->addDescriptor(new BLE2902());

  statusChar->setValue("WIFI_NOT_SET");

  service->start();

  BLEAdvertising *advertising =
    BLEDevice::getAdvertising();

  advertising->addServiceUUID(SERVICE_UUID);

  advertising->setScanResponse(true);
  setAdvertisedName();

  BLEDevice::startAdvertising();

  Serial.println(
    "BLE advertising as " + glassesName
  );
}

// ===========================
// Original deep sleep
// ===========================

void enterSleep() {

  Serial.println(
    "Configuring wake on BOOT button (GPIO0)..."
  );

  esp_sleep_disable_wakeup_source(ESP_SLEEP_WAKEUP_ALL);
  if (esp_sleep_enable_ext0_wakeup(GPIO_NUM_0, 0) != ESP_OK) {
    markActivity();
    sendStatus("SLEEP_FAILED");
    return;
  }
  sendStatus("SLEEPING");
  delay(500);
  // Stop wireless traffic before deep sleep.
  WiFi.disconnect(true);
  WiFi.mode(WIFI_OFF);
  delay(300);
  // Camera server shutdown must be coordinated with its HTTP handlers.
  // Do not deinitialise a camera while a handler may hold a frame buffer.
  BLEDevice::deinit(false);

  Serial.println("Entering deep sleep now");

  delay(100);

  esp_deep_sleep_start();
}

// Apply only between sessions; do not use while another client is streaming.
void handleCameraQuality() {
  if (sleepServer.header("X-Monologue-Device") != deviceId) {
    sleepServer.send(409, "text/plain", "Wrong glasses");
    return;
  }
  markActivity();
  sleepServer.sendHeader("X-Monologue-Device", deviceId);
  sensor_t *sensor = esp_camera_sensor_get();
  if (!sensor) {
    sleepServer.send(503, "text/plain", "Camera unavailable");
    return;
  }
  String size = sleepServer.arg("resolution");
  String q = sleepServer.arg("quality");
  framesize_t target;
  if (size == "QVGA") target = FRAMESIZE_QVGA;
  else if (size == "VGA") target = FRAMESIZE_VGA;
  else if (size == "SVGA") target = FRAMESIZE_SVGA;
  else if (size == "XGA") target = FRAMESIZE_XGA;
  else if (size == "SXGA") target = FRAMESIZE_SXGA;
  else if (size == "UXGA") target = FRAMESIZE_UXGA;
  else {
    sleepServer.send(400, "text/plain", "Unknown resolution");
    return;
  }
  int quality = q.toInt();
  if (q != String(quality) || quality < 10 || quality > 40 || target > maxCaptureSize) {
    sleepServer.send(400, "text/plain", "Unsupported resolution or JPEG quality");
    return;
  }
  String mode = sleepServer.arg("mode");
  if (mode.length() && mode != "saver" && mode != "performance") {
    sleepServer.send(400, "text/plain", "Unknown power mode");
    return;
  }
  if (mode.length()) {
    bool requestedSaver = mode == "saver";
    if (!powerPrefsReady) {
      sleepServer.send(503, "text/plain", "Power settings unavailable");
      return;
    }
    if (powerPrefs.getBool("saver", false) != requestedSaver &&
        powerPrefs.putBool("saver", requestedSaver) == 0) {
      sleepServer.send(503, "text/plain", "Could not save power mode");
      return;
    }
    if (!WiFi.setSleep(requestedSaver)) {
      sleepServer.send(503, "text/plain", "Wi-Fi power mode unavailable");
      return;
    }
    batterySaver = requestedSaver;
  }
  framesize_t previous = (framesize_t)sensor->status.framesize;
  int previousQuality = sensor->status.quality;
  if (sensor->set_framesize(sensor, target) != 0 ||
      sensor->status.framesize != target ||
      sensor->set_quality(sensor, quality) != 0 || sensor->status.quality != quality) {
    sensor->set_framesize(sensor, previous);
    sensor->set_quality(sensor, previousQuality);
    sleepServer.send(422, "text/plain", "Camera rejected settings");
    return;
  }
  String reply = "OK:" + size + ":" + String(quality);
  if (mode.length()) reply += ":" + mode;
  sleepServer.send(200, "text/plain", reply);
}

void handleSleep() {

  sleepServer.send(
    200,
    "text/plain",
    "Going to sleep until BOOT or RESET is pressed"
  );

  delay(200);

  enterSleep();
}

// ===========================
// WiFi provisioning
// ===========================

void startWiFi() {

  if (!cameraReady) {
    sendStatus("WIFI_FAILED");
    return;
  }
  if (ssid.isEmpty()) {

    sendStatus("WIFI_NOT_SET");

    return;
  }

  Serial.println("WiFi connecting");

  WiFi.persistent(false);

  WiFi.mode(WIFI_STA);

  WiFi.begin(
    ssid.c_str(),
    password.c_str()
  );

  WiFi.setSleep(batterySaver);

  wifiConnecting = true;

  wifiStartTime = millis();

  sendStatus("WIFI_CONNECTING");
}

void checkWiFi() {

  if (!wifiConnecting) {
    return;
  }

  if (WiFi.status() == WL_CONNECTED) {

    wifiConnecting = false;
    if (powerPrefsReady) {
      if (powerPrefs.getString("ssid", "") != ssid) powerPrefs.putString("ssid", ssid);
      if (powerPrefs.getString("pass", "") != password) powerPrefs.putString("pass", password);
    }

    Serial.println("WiFi connected");

    Serial.print("IP address: ");
    Serial.println(WiFi.localIP());

    if (!serversStarted) {

      startCameraServer();

      sleepServer.on(
        "/sleep",
        HTTP_GET,
        handleSleep
      );

      const char *headers[] = {"X-Monologue-Device"};
      sleepServer.collectHeaders(headers, 1);
      sleepServer.on("/camera-quality", HTTP_POST, handleCameraQuality);
      sleepServer.on("/awake", HTTP_POST, []() {
        if (sleepServer.header("X-Monologue-Device") != deviceId) {
          sleepServer.send(409, "text/plain", "Wrong glasses");
          return;
        }
        markActivity();
        sleepServer.sendHeader("X-Monologue-Device", deviceId);
        sleepServer.send(200, "text/plain", "OK");
      });
      sleepServer.begin();

      serversStarted = true;
    }

    Serial.println("Camera Ready!");

    Serial.print("Base URL: http://");
    Serial.println(WiFi.localIP());

    Serial.print("Image URL: http://");
    Serial.print(WiFi.localIP());
    Serial.println("/capture");

    Serial.print("Stream URL: http://");
    Serial.print(WiFi.localIP());
    Serial.println(":81/stream");

    Serial.print("Sleep URL: http://");
    Serial.print(WiFi.localIP());
    Serial.println(":82/sleep");

    reportWiFi();

  } else if (
    millis() - wifiStartTime >= 20000
  ) {

    wifiConnecting = false;

    WiFi.disconnect();

    sendStatus("WIFI_FAILED");
  }
}

// ===========================
// Original camera setup
// ===========================

bool initCamera() {

  camera_config_t config = {};

  config.ledc_channel = LEDC_CHANNEL_0;
  config.ledc_timer = LEDC_TIMER_0;

  config.pin_d0 = Y2_GPIO_NUM;
  config.pin_d1 = Y3_GPIO_NUM;
  config.pin_d2 = Y4_GPIO_NUM;
  config.pin_d3 = Y5_GPIO_NUM;
  config.pin_d4 = Y6_GPIO_NUM;
  config.pin_d5 = Y7_GPIO_NUM;
  config.pin_d6 = Y8_GPIO_NUM;
  config.pin_d7 = Y9_GPIO_NUM;

  config.pin_xclk = XCLK_GPIO_NUM;
  config.pin_pclk = PCLK_GPIO_NUM;
  config.pin_vsync = VSYNC_GPIO_NUM;
  config.pin_href = HREF_GPIO_NUM;

  config.pin_sccb_sda = SIOD_GPIO_NUM;
  config.pin_sccb_scl = SIOC_GPIO_NUM;

  config.pin_pwdn = PWDN_GPIO_NUM;
  config.pin_reset = RESET_GPIO_NUM;

  config.xclk_freq_hz = 20000000;

  config.frame_size = FRAMESIZE_UXGA;

  config.pixel_format = PIXFORMAT_JPEG;

  config.grab_mode = CAMERA_GRAB_WHEN_EMPTY;

  config.fb_location = CAMERA_FB_IN_PSRAM;

  config.jpeg_quality = 12;

  config.fb_count = 1;

  if (config.pixel_format == PIXFORMAT_JPEG) {

    if (psramFound()) {

      config.jpeg_quality = 10;

      config.fb_count = 1;

      config.grab_mode = CAMERA_GRAB_WHEN_EMPTY;

    } else {

      config.frame_size = FRAMESIZE_SVGA;

      config.fb_location = CAMERA_FB_IN_DRAM;
    }

  } else {

    config.frame_size = FRAMESIZE_240X240;

#if CONFIG_IDF_TARGET_ESP32S3
    config.fb_count = 2;
#endif

  }

#if defined(CAMERA_MODEL_ESP_EYE)

  pinMode(13, INPUT_PULLUP);
  pinMode(14, INPUT_PULLUP);

#endif

  esp_err_t err = esp_camera_init(&config);

  if (err != ESP_OK) {

    Serial.printf(
      "Camera init failed with error 0x%x\n",
      err
    );

    return false;
  }

  maxCaptureSize = config.frame_size;
  sensor_t *s = esp_camera_sensor_get();

  if (s == nullptr) {
    Serial.println("Camera sensor unavailable");
    esp_camera_deinit();
    return false;
  }

  if (s->id.PID == OV3660_PID) {

    s->set_vflip(s, 1);

    s->set_brightness(s, 1);

    s->set_saturation(s, -2);
  }

  if (config.pixel_format == PIXFORMAT_JPEG) {

    s->set_framesize(s, FRAMESIZE_QVGA);
  }

#if defined(CAMERA_MODEL_M5STACK_WIDE) || defined(CAMERA_MODEL_M5STACK_ESP32CAM)

  s->set_vflip(s, 1);

  s->set_hmirror(s, 1);

#endif

#if defined(CAMERA_MODEL_ESP32S3_EYE)

  s->set_vflip(s, 1);

#endif

#if defined(LED_GPIO_NUM)

  setupLedFlash();

#endif

  Serial.println("Camera init OK");

  return true;
}

void setup() {
  Serial.begin(115200);
  delay(3000);
  Serial.printf("Reset reason: %d, wake cause: %d\n", (int)esp_reset_reason(), (int)esp_sleep_get_wakeup_cause());
  powerPrefsReady = powerPrefs.begin("mono-power", false);
  batterySaver = powerPrefsReady && powerPrefs.getBool("saver", false);
  uint8_t mac[6];
  esp_efuse_mac_get_default(mac);
  char defaultName[24];
  snprintf(defaultName, sizeof(defaultName), "Monologue-%02X%02X%02X", mac[3], mac[4], mac[5]);
  glassesName = powerPrefsReady ? powerPrefs.getString("name", defaultName) : String(defaultName);
  if (powerPrefsReady) {
    idleMinutes = powerPrefs.getULong("idle", 15);
    ssid = powerPrefs.getString("ssid", "");
    password = powerPrefs.getString("pass", "");
  }
  markActivity();
  cameraReady = initCamera();
  cameraRetryAt = millis();
  startBluetooth();

  wifiRequested = !ssid.isEmpty();
  Serial.println("Waiting for app");
}

// ===========================
// Main loop
// ===========================

void loop() {

  if (!cameraReady && millis() - cameraRetryAt >= 5000) {
    cameraRetryAt = millis();
    cameraReady = initCamera();
  }

  if (restartAdvertising) {

    restartAdvertising = false;
    setAdvertisedName();

    BLEDevice::startAdvertising();
  }

  if (wifiRequested) {

    wifiRequested = false;

    startWiFi();
  }

  checkWiFi();

  if (idleMinutes.load() && millis() - lastActivity.load() >= idleMinutes.load() * 60000UL && !wifiConnecting) sleepRequested = true;

  if (sleepRequested) {

    sleepRequested = false;

    enterSleep();
  }

  if (serversStarted) {

    sleepServer.handleClient();
  }

  delay(10);
}
