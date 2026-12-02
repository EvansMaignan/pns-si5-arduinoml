
//Wiring code generated from an ArduinoML model
// Application name: DoorMonitor

long debounce = 200;
enum STATE {closed, open, doubleDoor};

STATE currentState = closed;

#include <LiquidCrystal.h>
LiquidCrystal lcd(2, 3, 4, 5, 6, 7, 8); // BUS 1


void stopActuators() {
	digitalWrite(11, LOW); // led off
}


void blinkError(int code) {
	for (int i = 0; i < code; i++) {
		digitalWrite(13, HIGH);
		delay(200);
		digitalWrite(13, LOW);
		delay(200);
	}
	delay(1000);
}


bool door1BounceGuard = false;
long door1LastDebounceTime = 0;

            

bool door2BounceGuard = false;
long door2LastDebounceTime = 0;

            

	void setup(){
		pinMode(11, OUTPUT); // led [Actuator]
		pinMode(13, OUTPUT); // red [ErrorLed]
		pinMode(10, INPUT); // door1 [Sensor]
		pinMode(12, INPUT); // door2 [Sensor]
		lcd.begin(16, 2); // lcd [Screen] on BUS 1
	}
	void loop() {
			int door1Value = digitalRead(10);
			int door2Value = digitalRead(12);
			switch(currentState){

				case closed:
					digitalWrite(11,LOW);
					lcd.setCursor(0, 0);
					lcd.print("D1 ");
					lcd.print(door1Value == HIGH ? "HIGH" : "LOW ");
					lcd.print(" D2 ");
					lcd.print(door2Value == HIGH ? "HIGH" : "LOW ");
					lcd.print(" ");
					lcd.setCursor(0, 1);
					lcd.print("LED ");
					lcd.print(digitalRead(11) == HIGH ? "HIGH" : "LOW ");
					lcd.print(" closed");
					lcd.print(" ");
		 			door1BounceGuard = millis() - door1LastDebounceTime > debounce;
		 			door2BounceGuard = millis() - door2LastDebounceTime > debounce;
					if( door1Value == HIGH && door2Value == HIGH && door1BounceGuard && door2BounceGuard) {
						door1LastDebounceTime = millis();
						door2LastDebounceTime = millis();
						currentState = doubleDoor;
						lcd.clear();
					}
					else if( (door1Value == HIGH && door2Value == LOW || door1Value == LOW && door2Value == HIGH) && door1BounceGuard && door2BounceGuard) {
						door1LastDebounceTime = millis();
						door2LastDebounceTime = millis();
						currentState = open;
					}
		
				break;
				case open:
					digitalWrite(11,HIGH);
					lcd.setCursor(0, 0);
					lcd.print("D1 ");
					lcd.print(door1Value == HIGH ? "HIGH" : "LOW ");
					lcd.print(" D2 ");
					lcd.print(door2Value == HIGH ? "HIGH" : "LOW ");
					lcd.print(" ");
					lcd.setCursor(0, 1);
					lcd.print("LED ");
					lcd.print(digitalRead(11) == HIGH ? "HIGH" : "LOW ");
					lcd.print(" open");
					lcd.print("   ");
		 			door1BounceGuard = millis() - door1LastDebounceTime > debounce;
		 			door2BounceGuard = millis() - door2LastDebounceTime > debounce;
					if( door1Value == HIGH && door2Value == HIGH && door1BounceGuard && door2BounceGuard) {
						door1LastDebounceTime = millis();
						door2LastDebounceTime = millis();
						currentState = doubleDoor;
						lcd.clear();
					}
					else if( door1Value == LOW && door2Value == LOW && door1BounceGuard && door2BounceGuard) {
						door1LastDebounceTime = millis();
						door2LastDebounceTime = millis();
						currentState = closed;
					}
		
				break;
				case doubleDoor:
					stopActuators();
					blinkError(3);
				break;
		}
	}
	
