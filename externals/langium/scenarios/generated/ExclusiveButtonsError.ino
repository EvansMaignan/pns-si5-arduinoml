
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


void blinkError(int code) {
	for (int i = 0; i < code; i++) {
		digitalWrite(13, HIGH);
		delay(200);
		digitalWrite(13, LOW);
		delay(200);
	}
	delay(1000);
}


bool btnABounceGuard = false;
long btnALastDebounceTime = 0;

            

bool btnBBounceGuard = false;
long btnBLastDebounceTime = 0;

            

	void setup(){
		pinMode(11, OUTPUT); // light [Actuator]
		pinMode(13, OUTPUT); // red [ErrorLed]
		pinMode(10, INPUT); // btnA [Sensor]
		pinMode(12, INPUT); // btnB [Sensor]
		screen.begin(16, 2); // screen [StateActuator] on BUS 1
	}
	void loop() {
			bool entering = currentState != lastState;
			lastState = currentState;
			int btnAValue = digitalRead(10);
			int btnBValue = digitalRead(12);
			switch(currentState){

				case idle:
					digitalWrite(11,LOW);
					if (entering) {
						screen.clear();
						screen.print("idle");
					}
		 			btnABounceGuard = millis() - btnALastDebounceTime > debounce;
		 			btnBBounceGuard = millis() - btnBLastDebounceTime > debounce;
					if( btnAValue == HIGH && btnBValue == HIGH && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
						btnBLastDebounceTime = millis();
						currentState = bothPressed;
					}
					else if( btnAValue == HIGH && btnBValue == LOW && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
						btnBLastDebounceTime = millis();
						currentState = pressA;
					}
					else if( btnAValue == LOW && btnBValue == HIGH && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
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
					if( btnBValue == HIGH && btnBBounceGuard) {
						btnBLastDebounceTime = millis();
						currentState = bothPressed;
					}
					else if( btnAValue == LOW && btnBValue == LOW && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
						btnBLastDebounceTime = millis();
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
					if( btnAValue == HIGH && btnABounceGuard) {
						btnALastDebounceTime = millis();
						currentState = bothPressed;
					}
					else if( btnAValue == LOW && btnBValue == LOW && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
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
					blinkError(1);
				break;
		}
	}
	
