#include <Wire.h>
#include "RTClib.h"
#include <LiquidCrystal_I2C.h>
#include <Stepper.h>

#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>

#define TOTAL_STEPS 2048
#define BUZZER_PIN 2
#define BUTTON_PIN 32

#define SERVICE_UUID "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
#define CHARACTERISTIC_UUID_RX "6E400002-B5A3-F393-E0A9-E50E24DCCA9E"
#define CHARACTERISTIC_UUID_TX "6E400003-B5A3-F393-E0A9-E50E24DCCA9E"

RTC_DS3231 rtc;
LiquidCrystal_I2C lcd(0x27,16,2);
Stepper stepper(TOTAL_STEPS,14,26,27,25);

BLEServer* pServer;
BLECharacteristic* pTxCharacteristic;

bool deviceConnected;
bool oldDeviceConnected;
String bleRxBuffer;
bool bleMsgReady;

#define MAX_SLOTS 20
int slots;
int stepsPerSlot;
int currentSlotPos;

enum systemstatus { WAIT_BT, SETUP, RUNNING };
systemstatus sysState;

bool alarmActive;
int activeSlot;

unsigned long buzzerTimer;
bool buzzerState;

#define BUZZ_ON_MS 400
#define BUZZ_OFF_MS 800
#define BUZZ_FREQ 4000

bool lastBtnState;
unsigned long pressStart;
#define LONG_PRESS_MS 3000

bool alarmRotated;

// ================= INIT =================
void initVars(){
  deviceConnected=false;
  oldDeviceConnected=false;
  bleRxBuffer="";
  bleMsgReady=false;
  slots=0;
  stepsPerSlot=0;
  currentSlotPos=0;
  sysState=WAIT_BT;
  alarmActive=false;
  activeSlot=-1;
  buzzerTimer=0;
  buzzerState=false;
  lastBtnState=HIGH;
  pressStart=0;
  alarmRotated=false;
}

// ================= HELPERS =================
void setConnected(){ deviceConnected=true; }
void setDisconnected(){ deviceConnected=false; }
void setRunning(){ sysState=RUNNING; }
void activateAlarm(){ alarmActive=true; }
void deactivateAlarm(){ alarmActive=false; }

// ================= BLE =================
class MyServerCallbacks: public BLEServerCallbacks{
  void onConnect(BLEServer* pServer){ setConnected(); Serial.println("[BLE] Connected"); }
  void onDisconnect(BLEServer* pServer){ setDisconnected(); Serial.println("[BLE] Disconnected"); }
};

class MyRxCallbacks: public BLECharacteristicCallbacks{
  void onWrite(BLECharacteristic* pCharacteristic){
    String rxValue=pCharacteristic->getValue();
    if(rxValue.length()>0){
      for(int i=0;i<rxValue.length();i++){
        char c=rxValue[i];
        bleRxBuffer.concat(c);
        if(c=='\n') bleMsgReady=true;
      }
    }
  }
};

String getBleMsgLine(){
  int pos=bleRxBuffer.indexOf('\n');
  if(pos<0) return "";
  String msg=bleRxBuffer.substring(0,pos);
  bleRxBuffer.remove(0,pos+1);
  if(bleRxBuffer.indexOf('\n')<0) bleMsgReady=false;
  msg.trim();
  return msg;
}

void blePrint(String msg){
  if(deviceConnected && pTxCharacteristic){
    pTxCharacteristic->setValue(msg.c_str());
    pTxCharacteristic->notify();
  }
}

void blePrintln(String msg){ blePrint(msg+"\n"); }

// ================= MOTOR =================
void configureSlots(int n){
  slots=n;
  stepsPerSlot=TOTAL_STEPS/n;
  currentSlotPos=0;
}

void rotateToSlot(int targetSlot){
  if(slots<=0) return;
  targetSlot%=slots;
  int diff=(targetSlot-currentSlotPos+slots)%slots;
  if(!diff){
    blePrintln("Already there");
    return;
  }
  stepper.step(diff*stepsPerSlot);
  currentSlotPos=targetSlot;
}

// ================= COMMANDS =================
void handleAppSetup(int n){
  if(n<1||n>MAX_SLOTS) return;
  configureSlots(n);
  setRunning();
}

void handleAppRotate(int n){
  if(slots<=0) return;
  activateAlarm();
  rotateToSlot(n);
}

void handleAppRotateNow(int n){
  if(slots<=0) return;
  deactivateAlarm();
  rotateToSlot(n);
}

// ================= SETUP =================
void setup(){
  Serial.begin(115200);
  initVars();

  Wire.begin(21,22);
  rtc.begin();

  lcd.init();
  lcd.backlight();

  pinMode(BUTTON_PIN,INPUT_PULLUP);
  pinMode(BUZZER_PIN,OUTPUT);

  stepper.setSpeed(15);

  BLEDevice::init("AUTOMED BOX");
  pServer=BLEDevice::createServer();
  pServer->setCallbacks(new MyServerCallbacks());

  BLEService* service=pServer->createService(SERVICE_UUID);

  pTxCharacteristic=service->createCharacteristic(
    CHARACTERISTIC_UUID_TX,
    BLECharacteristic::PROPERTY_NOTIFY
  );
  pTxCharacteristic->addDescriptor(new BLE2902());

  BLECharacteristic* rxChar=service->createCharacteristic(
    CHARACTERISTIC_UUID_RX,
    BLECharacteristic::PROPERTY_WRITE
  );
  rxChar->setCallbacks(new MyRxCallbacks());

  service->start();
  BLEDevice::startAdvertising();
}

// ================= LOOP =================
void loop(){

  if(deviceConnected && !oldDeviceConnected){
    oldDeviceConnected=true;
    blePrintln("CONNECTED");
  }

  if(!deviceConnected && oldDeviceConnected){
    BLEDevice::startAdvertising();
    oldDeviceConnected=false;
  }

  int btn=digitalRead(BUTTON_PIN);

  if(lastBtnState==HIGH && btn==LOW){
    pressStart=millis();
  }

  if(lastBtnState==LOW && btn==HIGH){
    unsigned long dur=millis()-pressStart;

    if(dur>LONG_PRESS_MS){
      ESP.restart();
    }
    else if(alarmActive){
      deactivateAlarm();
      blePrintln("MED TAKEN");
    }
  }

  lastBtnState=btn;

  while(bleMsgReady){
    String msg=getBleMsgLine();
    msg.toUpperCase();

    if(!msg.compareTo("PING")){
      blePrintln("PONG");
      continue;
    }

    if(msg.startsWith("SETUP:")){
      handleAppSetup(msg.substring(6).toInt());
      continue;
    }

    if(msg.startsWith("ROTATE_NOW:")){
      handleAppRotateNow(msg.substring(11).toInt());
      continue;
    }

    if(msg.startsWith("ROTATE:")){
      handleAppRotate(msg.substring(7).toInt());
      continue;
    }
  }

  delay(50);
}