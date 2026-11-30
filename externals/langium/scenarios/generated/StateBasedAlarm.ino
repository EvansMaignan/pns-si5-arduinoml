
//Wiring code generated from an ArduinoML model
// Application name: StateBasedAlarm

long debounce = 200;
enum STATE {off, onPressed, on, offPressed};

STATE currentState = off;

bool buttonBounceGuard = false;
long buttonLastDebounceTime = 0;

            

	void setup(){
		pinMode(12, OUTPUT); // led [Actuator]
		pinMode(10, INPUT); // button [Sensor]
	}
	void loop() {
			int buttonValue = digitalRead(10);
			switch(currentState){

				case off:
					digitalWrite(12,LOW);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( buttonValue == HIGH && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = onPressed;
					}
		
				break;
				case onPressed:
					digitalWrite(12,HIGH);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( buttonValue == LOW && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = on;
					}
		
				break;
				case on:
					digitalWrite(12,HIGH);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( buttonValue == HIGH && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = offPressed;
					}
		
				break;
				case offPressed:
					digitalWrite(12,LOW);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( buttonValue == LOW && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = off;
					}
		
				break;
		}
	}
	
