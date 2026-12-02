
//Wiring code generated from an ArduinoML model
// Application name: OperatorPrecedence

long debounce = 200;
enum STATE {andBeforeOr, notOnOneRead, parentheses, notOnGroup};

STATE currentState = andBeforeOr;

bool b1BounceGuard = false;
long b1LastDebounceTime = 0;

            

bool b2BounceGuard = false;
long b2LastDebounceTime = 0;

            

bool b3BounceGuard = false;
long b3LastDebounceTime = 0;

            

	void setup(){
		pinMode(11, OUTPUT); // led [Actuator]
		pinMode(10, INPUT); // b1 [Sensor]
		pinMode(12, INPUT); // b2 [Sensor]
		pinMode(13, INPUT); // b3 [Sensor]
	}
	void loop() {
			int b1Value = digitalRead(10);
			int b2Value = digitalRead(12);
			int b3Value = digitalRead(13);
			switch(currentState){

				case andBeforeOr:
					digitalWrite(11,LOW);
		 			b1BounceGuard = millis() - b1LastDebounceTime > debounce;
		 			b2BounceGuard = millis() - b2LastDebounceTime > debounce;
		 			b3BounceGuard = millis() - b3LastDebounceTime > debounce;
					if( (b1Value == HIGH || b2Value == HIGH && b3Value == LOW) && b1BounceGuard && b2BounceGuard && b3BounceGuard) {
						b1LastDebounceTime = millis();
						b2LastDebounceTime = millis();
						b3LastDebounceTime = millis();
						currentState = notOnOneRead;
					}
		
				break;
				case notOnOneRead:
					digitalWrite(11,HIGH);
		 			b1BounceGuard = millis() - b1LastDebounceTime > debounce;
		 			b2BounceGuard = millis() - b2LastDebounceTime > debounce;
					if( b1Value != HIGH && b2Value == HIGH && b1BounceGuard && b2BounceGuard) {
						b1LastDebounceTime = millis();
						b2LastDebounceTime = millis();
						currentState = parentheses;
					}
		
				break;
				case parentheses:
					digitalWrite(11,LOW);
		 			b1BounceGuard = millis() - b1LastDebounceTime > debounce;
		 			b2BounceGuard = millis() - b2LastDebounceTime > debounce;
		 			b3BounceGuard = millis() - b3LastDebounceTime > debounce;
					if( (b1Value == HIGH || b2Value == HIGH) && !(b3Value != HIGH) && b1BounceGuard && b2BounceGuard && b3BounceGuard) {
						b1LastDebounceTime = millis();
						b2LastDebounceTime = millis();
						b3LastDebounceTime = millis();
						currentState = notOnGroup;
					}
		
				break;
				case notOnGroup:
					digitalWrite(11,HIGH);
		 			b1BounceGuard = millis() - b1LastDebounceTime > debounce;
		 			b2BounceGuard = millis() - b2LastDebounceTime > debounce;
		 			b3BounceGuard = millis() - b3LastDebounceTime > debounce;
					if( (!(b1Value == HIGH && b2Value == LOW) || b3Value == HIGH) && b1BounceGuard && b2BounceGuard && b3BounceGuard) {
						b1LastDebounceTime = millis();
						b2LastDebounceTime = millis();
						b3LastDebounceTime = millis();
						currentState = andBeforeOr;
					}
		
				break;
		}
	}
	
