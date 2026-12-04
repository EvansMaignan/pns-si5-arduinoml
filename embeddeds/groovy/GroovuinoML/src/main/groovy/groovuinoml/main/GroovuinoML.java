package main.groovy.groovuinoml.main;

import java.io.File;

import groovy.lang.MissingPropertyException;

import main.groovy.groovuinoml.dsl.GroovuinoMLDSL;
import main.groovy.groovuinoml.dsl.InvalidModelException;

/**
 * This main takes one argument: the path to the Groovy script file to execute.
 * This Groovy script file must follow GroovuinoML DSL's rules.
 * 
 * "We've Got A Groovy Thing Goin'"!
 * 
 * @author Thomas Moreau
 */
public class GroovuinoML {
	public static void main(String[] args) {
		GroovuinoMLDSL dsl = new GroovuinoMLDSL();
		if(args.length > 0) {
			try {
				dsl.eval(new File(args[0]));
			} catch (InvalidModelException e) {
				// No sketch is generated: report every error, without a stack trace.
				for (String error : e.getErrors()) {
					System.err.println("error: " + error);
				}
				System.exit(1);
			} catch (MissingPropertyException e) {
				// A name used before (or without) being declared.
				System.err.println("error: unknown name '" + e.getProperty() + "'");
				System.exit(1);
			}
		} else {
			System.out.println("/!\\ Missing arg: Please specify the path to a Groovy script file to execute");
		}
	}
}
