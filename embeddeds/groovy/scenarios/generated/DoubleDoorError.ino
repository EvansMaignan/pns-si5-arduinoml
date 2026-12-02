// Wiring code generated from an ArduinoML model
// Application name: DoubleDoorError

long debounce = 200;

enum STATE {closed, open, doubleDoor};
STATE currentState = closed;

void blinkError(int code) {
	for (int i = 0; i < code; i++) {
		digitalWrite(13, HIGH);
		delay(200);
		digitalWrite(13, LOW);
		delay(200);
	}
	delay(1000);
}

boolean door1BounceGuard = false;
long door1LastDebounceTime = 0;

boolean door2BounceGuard = false;
long door2LastDebounceTime = 0;

void stopActuators() {
	digitalWrite(11, LOW); // led off
}

void setup(){
  pinMode(11, OUTPUT); // led [Actuator]
  pinMode(13, OUTPUT); // red [ErrorLed]
  pinMode(10, INPUT);  // door1 [Sensor]
  pinMode(12, INPUT);  // door2 [Sensor]
}

void loop() {
	switch(currentState){
		case closed:
			digitalWrite(11,LOW);
			door1BounceGuard = millis() - door1LastDebounceTime > debounce;
			door2BounceGuard = millis() - door2LastDebounceTime > debounce;
			if( digitalRead(10) == HIGH && digitalRead(12) == HIGH && door1BounceGuard && door2BounceGuard) {
				door1LastDebounceTime = millis();
				door2LastDebounceTime = millis();
				currentState = doubleDoor;
			}
			else if( (digitalRead(10) == HIGH && digitalRead(12) == LOW || digitalRead(10) == LOW && digitalRead(12) == HIGH) && door1BounceGuard && door2BounceGuard) {
				door1LastDebounceTime = millis();
				door2LastDebounceTime = millis();
				currentState = open;
			}
		break;
		case open:
			digitalWrite(11,HIGH);
			door1BounceGuard = millis() - door1LastDebounceTime > debounce;
			door2BounceGuard = millis() - door2LastDebounceTime > debounce;
			if( digitalRead(10) == HIGH && digitalRead(12) == HIGH && door1BounceGuard && door2BounceGuard) {
				door1LastDebounceTime = millis();
				door2LastDebounceTime = millis();
				currentState = doubleDoor;
			}
			else if( digitalRead(10) == LOW && digitalRead(12) == LOW && door1BounceGuard && door2BounceGuard) {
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
