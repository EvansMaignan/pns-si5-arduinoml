package io.github.mosser.arduinoml.kernel.behavioral;

import io.github.mosser.arduinoml.kernel.generator.Visitor;
import io.github.mosser.arduinoml.kernel.structural.SIGNAL;
import io.github.mosser.arduinoml.kernel.structural.Sensor;

import java.util.ArrayList;
import java.util.List;

/**
 * Transition fired when all its conditions hold at the same time (conjunction).
 */
public class SignalTransition extends Transition {

    private List<Condition> conditions = new ArrayList<Condition>();

    public List<Condition> getConditions() {
        return conditions;
    }

    public void addCondition(Sensor sensor, SIGNAL value) {
        conditions.add(new Condition(sensor, value));
    }

    // Single-condition accessors, kept for the existing samples: they work on the first condition.

    public Sensor getSensor() {
        return conditions.isEmpty() ? null : conditions.get(0).getSensor();
    }

    public void setSensor(Sensor sensor) {
        firstCondition().setSensor(sensor);
    }

    public SIGNAL getValue() {
        return conditions.isEmpty() ? null : conditions.get(0).getValue();
    }

    public void setValue(SIGNAL value) {
        firstCondition().setValue(value);
    }

    private Condition firstCondition() {
        if (conditions.isEmpty()) {
            conditions.add(new Condition());
        }
        return conditions.get(0);
    }

    @Override
    public void accept(Visitor visitor) {
        visitor.visit(this);
    }
}
