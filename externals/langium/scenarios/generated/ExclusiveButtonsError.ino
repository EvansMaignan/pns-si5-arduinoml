
//Wiring code generated from an ArduinoML model
// Application name: ExclusiveButtonsError

long debounce = 200;
enum STATE {idle, pressA, pressB, bothPressed};

STATE currentState = idle;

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
	}
	void loop() {
			int btnAValue = digitalRead(10);
			int btnBValue = digitalRead(12);
			switch(currentState){

				case idle:
					digitalWrite(11,LOW);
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
		 			btnABounceGuard = millis() - btnALastDebounceTime > debounce;
		 			btnBBounceGuard = millis() - btnBLastDebounceTime > debounce;
					if( btnAValue == HIGH && btnBValue == HIGH && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
						btnBLastDebounceTime = millis();
						currentState = bothPressed;
					}
					else if( btnAValue == LOW && btnBValue == HIGH && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
						btnBLastDebounceTime = millis();
						currentState = pressB;
					}
					else if( btnAValue == LOW && btnBValue == LOW && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
						btnBLastDebounceTime = millis();
						currentState = idle;
					}
		
				break;
				case pressB:
					digitalWrite(11,HIGH);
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
					else if( btnAValue == LOW && btnBValue == LOW && btnABounceGuard && btnBBounceGuard) {
						btnALastDebounceTime = millis();
						btnBLastDebounceTime = millis();
						currentState = idle;
					}
		
				break;
				case bothPressed:
					stopActuators();
					blinkError(1);
				break;
		}
	}
	
