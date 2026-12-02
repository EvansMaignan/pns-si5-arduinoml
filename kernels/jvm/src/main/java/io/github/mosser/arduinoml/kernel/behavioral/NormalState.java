package io.github.mosser.arduinoml.kernel.behavioral;

import io.github.mosser.arduinoml.kernel.generator.Visitor;

import java.util.ArrayList;
import java.util.List;

/**
 * A state that does its actions while the sketch is in it, and leaves through
 * the first of its transitions whose condition holds.
 */
public class NormalState extends State {

	private List<Action> actions = new ArrayList<Action>();
	private List<Transition> transitions = new ArrayList<Transition>();

	public List<Action> getActions() {
		return actions;
	}

	public void setActions(List<Action> actions) {
		this.actions = actions;
	}

	public List<Transition> getTransitions() {
		return transitions;
	}

	public void addTransition(Transition transition) {
		this.transitions.add(transition);
	}

	// Single-transition accessors, kept for the existing samples.

	public Transition getTransition() {
		return transitions.isEmpty() ? null : transitions.get(0);
	}

	public void setTransition(Transition transition) {
		this.transitions.clear();
		this.transitions.add(transition);
	}

	@Override
	public void accept(Visitor visitor) {
		visitor.visit(this);
	}
}
