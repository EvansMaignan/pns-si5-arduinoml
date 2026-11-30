
//Wiring code generated from an ArduinoML model
// Application name: ExclusiveButtonsError

long debounce = 200;
enum STATE {idle, pressA, pressB, bothPressed};

STATE currentState = idle;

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

				case idle:
					digitalWrite(11,LOW);
					if (entering) {
						screen.clear();
						screen.print("idle");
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
						currentState = pressB;
					}
		
				break;
				case pressA:
					digitalWrite(11,HIGH);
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
						currentState = idle;
					}
		
				break;
				case pressB:
					digitalWrite(11,HIGH);
					if (entering) {
						screen.clear();
						screen.print("pressB");
					}
		 			btnABounceGuard = millis() - btnALastDebounceTime > debounce;
		 			btnBBounceGuard = millis() - btnBLastDebounceTime > debounce;
					if( digitalRead(10) == HIGH && btnABounceGuard) {
						btnALastDebounceTime = millis();
						currentState = bothPressed;
					}
					else if( digitalRead(12) == LOW && btnBBounceGuard) {
						btnBLastDebounceTime = millis();
						currentState = idle;
					}
		
				break;
				case bothPressed:
					stopActuators();
					if (entering) {
						screen.clear();
						screen.print("E bothPressed");
					}
				break;
		}
	}
	
