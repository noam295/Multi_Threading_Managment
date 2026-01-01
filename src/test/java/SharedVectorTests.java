import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import memory.SharedMatrix;
import memory.SharedVector;
import memory.VectorOrientation;

public class SharedVectorTests {
    // test basic addition
    @Test
    public void testBasicAddition() {
        SharedVector v1 = new SharedVector(new double[] { 1.0, 2.0 }, VectorOrientation.ROW_MAJOR);
        SharedVector v2 = new SharedVector(new double[] { 3.0, 4.0 }, VectorOrientation.ROW_MAJOR);
        v1.add(v2);
        double[] res = new double[] { v1.get(0), v1.get(1) };
        if (res[0] != 4.0 || res[1] != 6.0) {
            throw new RuntimeException("Addition Logic Error");
        }
    }

    // test basic negation
    @Test
    public void testBasicNegation() {
        SharedVector v1 = new SharedVector(new double[] { 5.0, -2.0 }, VectorOrientation.ROW_MAJOR);
        v1.negate();
        double[] res = new double[] { v1.get(0), v1.get(1) };
        if (res[0] != -5.0 || res[1] != 2.0)
            throw new RuntimeException("Correctness Error: Negation result is wrong.");
    }

    // test basic dot product
    @Test
    public void testBasicDotProduct() {
        SharedVector row = new SharedVector(new double[] { 1.0, 2.0 }, VectorOrientation.ROW_MAJOR);
        SharedVector col = new SharedVector(new double[] { 3.0, 4.0 }, VectorOrientation.COLUMN_MAJOR);
        double result = row.dot(col); // (1*3)+(2*4)=11
        if (result != 11.0) {
            throw new RuntimeException("Dot Product Error: Expected 11.0 but got " + result);
        }
    }

    // test dimension mismatch for addition
    @Test
    public void testDimensionsAdd() {
        SharedVector v1 = new SharedVector(new double[] { 1.0 }, VectorOrientation.ROW_MAJOR);
        SharedVector v2 = new SharedVector(new double[] { 1.0, 2.0 }, VectorOrientation.ROW_MAJOR);
        assertThrows(IllegalArgumentException.class, () -> v1.add(v2));

    }

    // test dimension mismatch for dot product
    @Test
    public void testDimensionsDot() {
        SharedVector v1 = new SharedVector(new double[] { 1.0 }, VectorOrientation.ROW_MAJOR);
        SharedVector v2 = new SharedVector(new double[] { 2.0, 2.0 }, VectorOrientation.COLUMN_MAJOR);
        assertThrows(IllegalArgumentException.class, () -> v1.dot(v2));
    }

    // test logic error for dot product
    @Test
    public void testLogicDot() {
        SharedVector v1 = new SharedVector(new double[] { 1.0 }, VectorOrientation.ROW_MAJOR);
        SharedVector v2 = new SharedVector(new double[] { 2.0, 2.0 }, VectorOrientation.ROW_MAJOR);
        assertThrows(IllegalArgumentException.class, () -> v1.dot(v2));
    }

    // test basic transpose
    @Test
    public void testBasicTranspose() {
        SharedVector v1 = new SharedVector(new double[] { 1.0, 2.0 }, VectorOrientation.ROW_MAJOR);
        v1.transpose();
        if (v1.getOrientation() == VectorOrientation.ROW_MAJOR)
            throw new RuntimeException("Transpose Correctness Error: Orientation is wrong.");
    }

    // test logic error for vec-mat multiplication
    @Test
    public void testLogicVecMatMul() {
        SharedVector v1 = new SharedVector(new double[] { 1.0, 2.0 }, VectorOrientation.ROW_MAJOR);
        SharedMatrix m1 = new SharedMatrix(new double[][] { { 1.0, 2.0 }, { 3.0, 4.0 } });
        assertThrows(IllegalArgumentException.class, () -> v1.vecMatMul(m1));
    }

    // Edge Case: Scalar (1x1) Matrix
    // Verifies the engine handles the smallest possible valid matrix.
    @Test
    public void testScalarMatrix() {
        SharedVector v1 = new SharedVector(new double[] { 5.0 }, VectorOrientation.ROW_MAJOR);
        SharedVector v2 = new SharedVector(new double[] { 10.0 }, VectorOrientation.ROW_MAJOR);
        v1.add(v2);
        if (v1.get(0) != 15.0)
            throw new RuntimeException("Scalar Edge Case Error: 5+10 should be 15.");

    }

    // Edge Case: Zero Vectors
    // Verifies that multiplying by zero doesn't cause unexpected behavior.
    @Test
    public void testZeroMultiplication() {
        SharedVector row = new SharedVector(new double[] { 0.0, 0.0 }, VectorOrientation.ROW_MAJOR);
        SharedVector col = new SharedVector(new double[] { 5.0, 10.0 }, VectorOrientation.COLUMN_MAJOR);
        double result = row.dot(col);
        if (result != 0.0)
            throw new RuntimeException("Zero Edge Case Error: Result should be 0.0.");
    }

    // Edge Case: Negation of Negative Values
    // Ensures that -(-x) correctly returns x.
    @Test
    public void testDoubleNegation() {
        SharedVector v = new SharedVector(new double[] { -1.5, 0.0 }, VectorOrientation.ROW_MAJOR);
        v.negate();
        v.negate();
        if (v.get(0) != -1.5 || v.get(1) != 0.0) {
            throw new RuntimeException("Negation Edge Case Error: double Negating -1.5 should yield -1.5.");
        }
    }

    // Edge Case: Large Dimensions (Dimension Check)
    // Ensures your error handling catches mismatches even when one vector is much
    // larger.
    @Test
    public void testExtremeDimensionMismatch() {
        SharedVector small = new SharedVector(new double[] { 1.0 }, VectorOrientation.ROW_MAJOR);
        SharedVector large = new SharedVector(new double[1000], VectorOrientation.ROW_MAJOR);

        // Should trigger IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () -> small.add(large));
    }

}