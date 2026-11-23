
//Wiring code generated from an ArduinoML model
// Application name: DoubleDoorError

long debounce = 200;
enum STATE {closed, open, doubleDoor};

STATE currentState = closed;

void blinkError(int pin, int code) {
	digitalWrite(11, LOW); // led off
	for (int i = 0; i < code; i++) {
		digitalWrite(pin, HIGH);
		delay(200);
		digitalWrite(pin, LOW);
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
		pinMode(12, OUTPUT); // status [StateActuator]
		pinMode(8, INPUT); // door1 [Sensor]
		pinMode(9, INPUT); // door2 [Sensor]
	}
	void loop() {
			switch(currentState){

				case closed:
					digitalWrite(12, LOW); // status idle
					digitalWrite(11,LOW);
		 			door1BounceGuard = millis() - door1LastDebounceTime > debounce;
		 			door2BounceGuard = millis() - door2LastDebounceTime > debounce;
					if( digitalRead(8) == HIGH && digitalRead(9) == HIGH && door1BounceGuard && door2BounceGuard) {
						door1LastDebounceTime = millis();
						door2LastDebounceTime = millis();
						currentState = doubleDoor;
					}
					else if( digitalRead(8) == HIGH && door1BounceGuard) {
						door1LastDebounceTime = millis();
						currentState = open;
					}
					else if( digitalRead(9) == HIGH && door2BounceGuard) {
						door2LastDebounceTime = millis();
						currentState = open;
					}
		
				break;
				case open:
					digitalWrite(12, HIGH); // status busy
					digitalWrite(11,HIGH);
		 			door1BounceGuard = millis() - door1LastDebounceTime > debounce;
		 			door2BounceGuard = millis() - door2LastDebounceTime > debounce;
					if( digitalRead(8) == HIGH && digitalRead(9) == HIGH && door1BounceGuard && door2BounceGuard) {
						door1LastDebounceTime = millis();
						door2LastDebounceTime = millis();
						currentState = doubleDoor;
					}
					else if( digitalRead(8) == LOW && digitalRead(9) == LOW && door1BounceGuard && door2BounceGuard) {
						door1LastDebounceTime = millis();
						door2LastDebounceTime = millis();
						currentState = closed;
					}
		
				break;
				case doubleDoor:
					blinkError(12, 3); // status
				break;
		}
	}
	
