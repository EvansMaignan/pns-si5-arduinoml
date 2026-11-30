
//Wiring code generated from an ArduinoML model
// Application name: CodeLockDemo

long debounce = 200;
enum STATE {locked, pressA, waitB, unlocked, locking, bothPressed, wrongCode};

STATE currentState = locked;

#include <LiquidCrystal.h>
LiquidCrystal screen(2, 3, 4, 5, 6, 7, 8); // BUS 1
int lastState = -1;


void stopActuators() {
	digitalWrite(11, LOW); // light off
}


bool btnABounceGuard = false;
long btnALastDebounceTime = 0;

            

bool btnBBounceGuard = false;
long btnBLastDebounceTime = 0;

            

	void setup(){
		pinMode(11, OUTPUT); // light [Actuator]
		pinMode(10, INPUT); // btnA [Sensor]
		pinMode(12, INPUT); // btnB [Sensor]
		screen.begin(16, 2); // screen [StateActuator] on BUS 1
	}
	void loop() {
			bool entering = currentState != lastState;
			lastState = currentState;
			switch(currentState){

				case locked:
					digitalWrite(11,LOW);
					if (entering) {
						screen.clear();
						screen.print("locked");
					}
		 			btnABounceGuard = millis() - btnALastDebounceTime > debounce;
		 			btnBBounceGuard = millis() - btnBLastDebounceTime > debounce;
					if( digitalRead(10) == HIGH && digitalRead(12) == HIGH && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
						btnBLastDebounceTime = millis();
						currentState = bothPressed;
					}
					else if( digitalRead(10) == HIGH && btnABounceGuard) {
						btnALastDebounceTime = millis();
						currentState = pressA;
					}
					else if( digitalRead(12) == HIGH && btnBBounceGuard) {
						btnBLastDebounceTime = millis();
						currentState = wrongCode;
					}
		
				break;
				case pressA:
					digitalWrite(11,LOW);
					if (entering) {
						screen.clear();
						screen.print("pressA");
					}
		 			btnBBounceGuard = millis() - btnBLastDebounceTime > debounce;
		 			btnABounceGuard = millis() - btnALastDebounceTime > debounce;
					if( digitalRead(12) == HIGH && btnBBounceGuard) {
						btnBLastDebounceTime = millis();
						currentState = bothPressed;
					}
					else if( digitalRead(10) == LOW && btnABounceGuard) {
						btnALastDebounceTime = millis();
						currentState = waitB;
					}
		
				break;
				case waitB:
					digitalWrite(11,LOW);
					if (entering) {
						screen.clear();
						screen.print("waitB");
					}
		 			btnABounceGuard = millis() - btnALastDebounceTime > debounce;
		 			btnBBounceGuard = millis() - btnBLastDebounceTime > debounce;
					if( digitalRead(10) == HIGH && btnABounceGuard) {
						btnALastDebounceTime = millis();
						currentState = wrongCode;
					}
					else if( digitalRead(12) == HIGH && btnBBounceGuard) {
						btnBLastDebounceTime = millis();
						currentState = unlocked;
					}
		
				break;
				case unlocked:
					digitalWrite(11,HIGH);
					if (entering) {
						screen.clear();
						screen.print("unlocked");
					}
		 			btnABounceGuard = millis() - btnALastDebounceTime > debounce;
					if( digitalRead(10) == HIGH && btnABounceGuard) {
						btnALastDebounceTime = millis();
						currentState = locking;
					}
		
				break;
				case locking:
					digitalWrite(11,LOW);
					if (entering) {
						screen.clear();
						screen.print("locking");
					}
		 			btnABounceGuard = millis() - btnALastDebounceTime > debounce;
					if( digitalRead(10) == LOW && btnABounceGuard) {
						btnALastDebounceTime = millis();
						currentState = locked;
					}
		
				break;
				case bothPressed:
					stopActuators();
					if (entering) {
						screen.clear();
						screen.print("E bothPressed");
					}
				break;
				case wrongCode:
					stopActuators();
					if (entering) {
						screen.clear();
						screen.print("E wrongCode");
					}
				break;
		}
	}
	
