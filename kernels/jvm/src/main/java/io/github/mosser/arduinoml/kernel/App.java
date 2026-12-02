package io.github.mosser.arduinoml.kernel;

import io.github.mosser.arduinoml.kernel.behavioral.ErrorState;
import io.github.mosser.arduinoml.kernel.behavioral.NormalState;
import io.github.mosser.arduinoml.kernel.generator.Visitable;
import io.github.mosser.arduinoml.kernel.generator.Visitor;
import io.github.mosser.arduinoml.kernel.structural.Brick;

import java.util.ArrayList;
import java.util.List;

// Normal states and error states are separate collections.
public class App implements NamedElement, Visitable {

	private String name;
	private List<Brick> bricks = new ArrayList<Brick>();
	private List<NormalState> states = new ArrayList<NormalState>();
	private List<ErrorState> errorStates = new ArrayList<ErrorState>();
	private NormalState initial;

	@Override
	public String getName() {
		return name;
	}

	@Override
	public void setName(String name) {
		this.name = name;
	}

	public List<Brick> getBricks() {
		return bricks;
	}

	public void setBricks(List<Brick> bricks) {
		this.bricks = bricks;
	}

	public List<NormalState> getStates() {
		return states;
	}

	public void setStates(List<NormalState> states) {
		this.states = states;
	}

	public List<ErrorState> getErrorStates() {
		return errorStates;
	}

	public void setErrorStates(List<ErrorState> errorStates) {
		this.errorStates = errorStates;
	}

	public NormalState getInitial() {
		return initial;
	}

	public void setInitial(NormalState initial) {
		this.initial = initial;
	}

	@Override
	public void accept(Visitor visitor) {
		visitor.visit(this);
	}
}
