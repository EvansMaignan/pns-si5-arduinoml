
//Wiring code generated from an ArduinoML model
// Application name: DualCheckAlarm

long debounce = 200;
enum STATE {off, on};

STATE currentState = off;

bool button1BounceGuard = false;
long button1LastDebounceTime = 0;

            

bool button2BounceGuard = false;
long button2LastDebounceTime = 0;

            

	void setup(){
		pinMode(11, OUTPUT); // buzzer [Actuator]
		pinMode(10, INPUT); // button1 [Sensor]
		pinMode(12, INPUT); // button2 [Sensor]
	}
	void loop() {
			switch(currentState){

				case off:
					digitalWrite(11,LOW);
		 			button1BounceGuard = millis() - button1LastDebounceTime > debounce;
		 			button2BounceGuard = millis() - button2LastDebounceTime > debounce;
					if( digitalRead(10) == HIGH && digitalRead(12) == HIGH && button1BounceGuard && button2BounceGuard) {
						button1LastDebounceTime = millis();
						button2LastDebounceTime = millis();
						currentState = on;
					}
		
				break;
				case on:
					digitalWrite(11,HIGH);
		 			button1BounceGuard = millis() - button1LastDebounceTime > debounce;
		 			button2BounceGuard = millis() - button2LastDebounceTime > debounce;
					if( digitalRead(10) == LOW && button1BounceGuard) {
						button1LastDebounceTime = millis();
						currentState = off;
					}
					else if( digitalRead(12) == LOW && button2BounceGuard) {
						button2LastDebounceTime = millis();
						currentState = off;
					}
		
				break;
		}
	}
	
