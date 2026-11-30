
//Wiring code generated from an ArduinoML model
// Application name: MultiStateAlarm

long debounce = 200;
enum STATE {off, buzzPressed, buzz, ledPressed, ledOn, offPressed};

STATE currentState = off;

bool buttonBounceGuard = false;
long buttonLastDebounceTime = 0;

            

	void setup(){
		pinMode(12, OUTPUT); // led [Actuator]
		pinMode(11, OUTPUT); // buzzer [Actuator]
		pinMode(10, INPUT); // button [Sensor]
	}
	void loop() {
			switch(currentState){

				case off:
					digitalWrite(12,LOW);
					digitalWrite(11,LOW);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( digitalRead(10) == HIGH && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = buzzPressed;
					}
		
				break;
				case buzzPressed:
					digitalWrite(12,LOW);
					digitalWrite(11,HIGH);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( digitalRead(10) == LOW && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = buzz;
					}
		
				break;
				case buzz:
					digitalWrite(12,LOW);
					digitalWrite(11,HIGH);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( digitalRead(10) == HIGH && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = ledPressed;
					}
		
				break;
				case ledPressed:
					digitalWrite(12,HIGH);
					digitalWrite(11,LOW);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( digitalRead(10) == LOW && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = ledOn;
					}
		
				break;
				case ledOn:
					digitalWrite(12,HIGH);
					digitalWrite(11,LOW);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( digitalRead(10) == HIGH && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = offPressed;
					}
		
				break;
				case offPressed:
					digitalWrite(12,LOW);
					digitalWrite(11,LOW);
		 			buttonBounceGuard = millis() - buttonLastDebounceTime > debounce;
					if( digitalRead(10) == LOW && buttonBounceGuard) {
						buttonLastDebounceTime = millis();
						currentState = off;
					}
		
				break;
		}
	}
	
