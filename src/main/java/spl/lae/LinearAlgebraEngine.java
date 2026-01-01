package spl.lae;

import parser.*;
import memory.*;
import scheduling.*;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

public class LinearAlgebraEngine {

    private SharedMatrix leftMatrix = new SharedMatrix();
    private SharedMatrix rightMatrix = new SharedMatrix();
    private TiredExecutor executor;

    public LinearAlgebraEngine(int numThreads) {
        // TODO: create executor with given thread count
        executor = new TiredExecutor(numThreads);
    }

    public ComputationNode run(ComputationNode computationRoot) {
        // TODO: resolve computation tree step by step until final matrix is produced
        try {
            computationRoot.associativeNesting(); // optimize tree by the correct order of operations
            // repeatedly find and resolve computable nodes until root is resolved (matrix)
            while (computationRoot.getNodeType() != ComputationNodeType.MATRIX) {
                ComputationNode toResolvNode = computationRoot.findResolvable();
                if (toResolvNode != null) { // found a node to resolve
                    loadAndCompute(toResolvNode); // load matrices and compute
                }
            }
            return computationRoot;
        } catch (Exception e) { // catch any exception and print error message for easier debugging
            System.out.println("Error during computation: " + e.getMessage());
            e.printStackTrace();
            return null;
        } finally { // make sure to shutdown the executor at the end
            System.out.println("[LAE] Linear Algebra Engine finished. shutting down the engine.");
            //using try-catch because shutdown may throw InterruptedException
            try {
                executor.shutdown();
            } catch (InterruptedException e) {
                System.out.println("[LAE] Interrupted while shutting down executor: " + e.getMessage());
                Thread.currentThread().interrupt(); // restore interrupt status
            }
            System.out.println("[LAE] Linear Algebra Engine shut down successfully.");
        }
    }

    public void loadAndCompute(ComputationNode node) {
        // TODO: load operand matrices
        // TODO: create compute tasks & submit tasks to executor
        List<ComputationNode> children = node.getChildren(); // get operand and child nodes
        leftMatrix.loadRowMajor(children.get(0).getMatrix()); // load left matrix
        List<Runnable> tasks = null; // tasks to submit to executor to compute the node

        // load right matrix if needed and create tasks based on operation type
        switch (node.getNodeType()) {
            case ADD:
                if (children.size() < 2) {
                    throw new IllegalArgumentException("[LAE:] Illegal operation: binary operator requires at least 2 operands\"");
                }
                // load right matrix
                rightMatrix.loadRowMajor(children.get(1).getMatrix());
                // check dimension compatibility
                if (leftMatrix.length() != rightMatrix.length() || 
                    (leftMatrix.length() > 0 && leftMatrix.get(0).length() != rightMatrix.get(0).length())) {
                    throw new IllegalArgumentException("[LAE:] Illegal operation: dimensions mismatch");
                }
                // create addition tasks
                tasks = createAddTasks();
                break;
            case MULTIPLY:
                if (children.size() < 2) {
                    throw new IllegalArgumentException("[LAE:] Illegal operation: binary operator requires at least 2 operands");
                }
                rightMatrix.loadColumnMajor(children.get(1).getMatrix());
                if (leftMatrix.length() > 0 && rightMatrix.length() > 0) {
                    int leftCols = leftMatrix.get(0).length();
                    int rightRows = rightMatrix.get(0).length(); // right matrix is column-major, so length() gives rows
                    if (leftCols != rightRows) {
                        throw new IllegalArgumentException("Illegal operation: dimensions mismatch");
                    }
                }
                tasks = createMultiplyTasks();
                break;
            case NEGATE:
                if (children.size() != 1) {
                    throw new IllegalArgumentException("Illegal operation: unary operator requires exactly 1 operand");
                }
                tasks = createNegateTasks();
                break;
            case TRANSPOSE:
                if (children.size() != 1) {
                    throw new IllegalArgumentException("Illegal operation: unary operator requires exactly 1 operand");
                }
                tasks = createTransposeTasks();
                break;
            default:
                throw new IllegalArgumentException("Unsupported operation: " + node.getNodeType());
        }
        
        executor.submitAll(tasks); // submit all tasks to executor and wait for completion
        
        double[][] result = leftMatrix.readRowMajor(); // read result from left matrix
        node.resolve(result);// using resolve to set the matrix and change the node type to MATRIX
    }

    public List<Runnable> createAddTasks() {
        // TODO: return tasks that perform row-wise addition
        List<Runnable> tasks = new ArrayList<Runnable>();
        for (int i = 0; i < leftMatrix.length(); i++) {
            final int rowIndex = i;
            tasks.add(() -> {
                SharedVector rowLeft = leftMatrix.get(rowIndex);
                SharedVector rowRight = rightMatrix.get(rowIndex);
                rowLeft.add(rowRight);
            });
        }
        return tasks;
    }

    public List<Runnable> createMultiplyTasks() {
        // TODO: return tasks that perform row × matrix multiplication
        List<Runnable> tasks = new ArrayList<Runnable>();
        for (int i = 0; i < leftMatrix.length(); i++) {
            final int rowIndex = i;
            tasks.add(() -> {
                SharedVector row = leftMatrix.get(rowIndex);
                row.vecMatMul(rightMatrix);
            });
        }
        return tasks;
    }

    public List<Runnable> createNegateTasks() {
        // TODO: return tasks that negate rows
        List<Runnable> tasks = new ArrayList<Runnable>();
        for (int i = 0; i < leftMatrix.length(); i++) {
            final int rowIndex = i;
            tasks.add(() -> {
                SharedVector row = leftMatrix.get(rowIndex);
                row.negate();
            });
        }
        return tasks;
    }

    public List<Runnable> createTransposeTasks() {
        // TODO: return tasks that transpose rows
        List<Runnable> tasks = new ArrayList<Runnable>();
        for (int i = 0; i < leftMatrix.length(); i++) {
            final int rowIndex = i;
            tasks.add(() -> {
                SharedVector row = leftMatrix.get(rowIndex);
                row.transpose();
            });
        }
        return tasks;
    }

    public String getWorkerReport() {
        // TODO: return summary of worker activity
        return executor.getWorkerReport(); // use executor's method to get the report
    }

    // Public methods below are for testing purposes only
    public void SetMatricesForTests(double[][] matrix) {    
        leftMatrix.loadRowMajor(matrix);
        rightMatrix.loadRowMajor(matrix);
    }
    public void SetMatricesForMulTest(double[][] matrix) {    
        leftMatrix.loadRowMajor(matrix);
        rightMatrix.loadColumnMajor(matrix);
    }
}
