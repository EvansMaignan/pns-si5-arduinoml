package main.groovy.groovuinoml.dsl;

import java.util.List;

/**
 * Thrown when a model cannot run on the board: holds every error found.
 */
public class InvalidModelException extends RuntimeException {

	private final List<String> errors;

	public InvalidModelException(List<String> errors) {
		super(errors.size() + " error(s) in the model");
		this.errors = errors;
	}

	public List<String> getErrors() {
		return errors;
	}
}
