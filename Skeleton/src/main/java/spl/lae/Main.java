package spl.lae;
import java.io.IOException;

import parser.*;

public class Main {
    public static void main(String[] args) throws IOException {
      // TODO: main

      for (int i = 1; i <= 6; i++) {
        String inputFileName = "example" + i + ".json";
        String outputFileName = "my_result" + i + ".json";

        LinearAlgebraEngine engine = new LinearAlgebraEngine(3); 
        try{
          System.out.println("--- Processing " + inputFileName + " ---");
          InputParser parser = new InputParser(); 
          ComputationNode root = parser.parse(inputFileName);
        
          System.out.println("Calculating...");
          ComputationNode res = engine.run(root); 
          double[][] ResultMatrix = res.getMatrix(); 
          OutputWriter.write(ResultMatrix, outputFileName);
          System.out.println("Finished. Wrote to " + outputFileName);
        }
        catch (Exception e) {
          System.err.println("Error in file " + inputFileName);
          System.err.println("Cause: " + e.getMessage());
          e.printStackTrace();
          
        }
      }
   }
}