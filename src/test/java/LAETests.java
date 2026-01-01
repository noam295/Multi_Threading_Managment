import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import memory.SharedMatrix;
import memory.SharedVector;
import memory.VectorOrientation;
import parser.ComputationNode;
import parser.ComputationNodeType;
import spl.lae.LinearAlgebraEngine;

public class LAETests{
     
    //Task creation and decomposition for addition - Verifies that for a matrix with 5 rows, the engine creates exactly 5 tasks.
    @Test
    public void testAddTasksDecomposition() {
        LinearAlgebraEngine engine = new LinearAlgebraEngine(4);
        double[][] matrix = new double[][]{{1, 1}, {2, 2}, {3, 3}, {4, 4}, {5, 5}};
        engine.SetMatricesForTests(matrix);
        List<Runnable> tasks = engine.createAddTasks();
        
        if (tasks.size() != 5) {
            throw new RuntimeException("Decomposition Error: Expected 5 tasks for 5 rows, but got " + tasks.size());
        }
    }

    //Task creation and decomposition for negation - Verifies that for a matrix with 5 rows, the engine creates exactly 5 tasks.
    @Test
    public void testNegateTasksDecomposition() {
        LinearAlgebraEngine engine = new LinearAlgebraEngine(2);
        double[][] matrix = new double[][]{{1, 1}, {2, 2}, {3, 3}, {4, 4}, {5, 5}};
        engine.SetMatricesForTests(matrix);
        
        List<Runnable> tasks = engine.createNegateTasks();
        
        if (tasks.size() != 5) {
            throw new RuntimeException("Decomposition Error: Expected 5 negation tasks but got "+tasks.size() +" tasks.");
        }
    }

    //Task creation and decomposition for multiplication - Verifies that for a matrix with 5 rows, the engine creates exactly 5 tasks.
    @Test
    public void testMultiplyTasksDecomposition() {
        LinearAlgebraEngine engine = new LinearAlgebraEngine(2);
        double[][] matrix = new double[][]{{1, 1}, {2, 2}, {3, 3}, {4, 4}, {5, 5}};
        engine.SetMatricesForMulTest(matrix);
        
        List<Runnable> tasks = engine.createMultiplyTasks();
        
        if (tasks.size() != 5) {
            throw new RuntimeException("Decomposition Error: Expected 5 multiplication tasks but got "+tasks.size() +" tasks.");
        }
    }

    //Task creation and decomposition for tranposition - Verifies that for a matrix with 5 rows, the engine creates exactly 5 tasks.
    @Test
    public void testTransposeTasksDecomposition() {
        LinearAlgebraEngine engine = new LinearAlgebraEngine(3);
        double[][] matrix = new double[][]{{1, 1}, {2, 2}, {3, 3}, {4, 4}, {5, 5}};
        engine.SetMatricesForTests(matrix);
        
        List<Runnable> tasks = engine.createTransposeTasks();
        
        if (tasks.size() != 5) {
            throw new RuntimeException("Decomposition Error: Expected 5 transposition tasks but got "+tasks.size() +" tasks.");
        }
    } 

}