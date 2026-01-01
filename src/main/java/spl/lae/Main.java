package spl.lae;

import java.io.IOException;
import java.text.ParseException;

import parser.*;
import memory.*;
import scheduling.*;

import java.util.ArrayList;
import java.util.List;

public class Main {
  public static void main(String[] args) throws IOException {
    
    //we added some print statments for easier debugging and understanding the flow of the program
 
    System.out.println("Linear Algebra Engine started.");
    // Validate command-line arguments, expecting 3 arguments: num_threads, input_file, output_file
    if (args.length != 3) {
      System.err.println("Usage: java Main <num_threads> <input_file> <output_file>");
      System.exit(1);
    }

    int numThreads = 0;
    //using try catch to make sure the first argument is a valid integer
    try {
      numThreads = Integer.parseInt(args[0]);
      if (numThreads < 1) {
        System.err.println("Error: num_threads must be at least 1. got : " + numThreads);
        System.exit(1);
      }
    } catch (NumberFormatException e) {
      System.err.println("Error: num_threads must be an integer. got : " + args[0]);
      System.exit(1);
    }
    // Read input and output file paths from command-line arguments
    String inputFilePath = args[1];
    String outputFilePath = args[2];
    //using try catch to handle any exception that might occur during parsing or computation
    try {
      System.out.println("Parsing input file: " + inputFilePath);

      // Parse the input file to create the computation tree
      InputParser parser = new InputParser();
      ComputationNode computationRoot = parser.parse(inputFilePath);
      System.out.println("Input file parsed successfully.");
      System.out.println("creating Linear Algebra Engine with " + numThreads + " threads.");

      LinearAlgebraEngine lae = new LinearAlgebraEngine(numThreads); // create LAE 

      System.out.println("lae created successfully. running computation.");
      ComputationNode resultNode = lae.run(computationRoot); // run the computation
      // if the computation failed, resultNode will be null
      if (resultNode == null) {
        throw new RuntimeException("Computation failed - result node is null");
      }
      System.out.println("Computation completed successfully.");
      System.out.println("Writing result to output file: " + outputFilePath);

      // Write the result matrix to the output file and print worker report
      double[][] result = resultNode.getMatrix();
      OutputWriter.write(result, outputFilePath);
      System.out.println("Result written to output file successfully.");
      System.out.println(lae.getWorkerReport()); // print worker report
      System.out.println("Linear Algebra Engine finished successfully.");
    } catch (Exception e) { // catch any exception and write error message into output file + stack trace for easier debugging
      OutputWriter.write(e.getMessage(), outputFilePath); // write error message to output file
      System.err.println("An error occurred during computation: " + e.getMessage());
      e.printStackTrace();
      System.exit(1);
    }
  }
}