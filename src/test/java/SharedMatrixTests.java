import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import memory.SharedMatrix;
import memory.SharedVector;
import memory.VectorOrientation;
import spl.lae.LinearAlgebraEngine;

public class SharedMatrixTests {
    
    //Edge Case: Single-row matrix.
    @Test
    public void testSingleRowMatrix() {
        double[][] data = {{10.0, 20.0, 30.0}};
        SharedMatrix matrix = new SharedMatrix(data);
        if (matrix.length() != 1) {
            throw new RuntimeException("Edge Case Error: Single-row matrix count mismatch.");
        }
    }

    //Edge Case: Null matrix data.
    @Test
    public void testNullMatrix() {
        double[][] data = null;
        // Should handle null input by throwing an exception
        assertThrows(IllegalArgumentException.class, () -> new SharedMatrix(data));
    }

    //Edge Case: Non-uniform row/col lengths (Ragged Matrix).
    @Test
    public void testRaggedMatrixInput() {
        double[][] raggedData = {
            {1.0, 2.0},
            {3.0, 4.0, 5.0}
        };
        assertThrows(IllegalArgumentException.class, () -> new SharedMatrix(raggedData));
    }
}
