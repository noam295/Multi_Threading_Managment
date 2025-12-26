package memory;

public class SharedMatrix {

    private volatile SharedVector[] vectors = {}; // underlying vectors

    public SharedMatrix() {
        // TODO: initialize empty matrix
        vectors = new SharedVector[0];
    }

    public SharedMatrix(double[][] matrix) {
        // TODO: construct matrix as row-major SharedVectors
        if (matrix == null) {
            throw new IllegalArgumentException("SharedMatrix Error: Matrix is empty");
        }
        loadRowMajor(matrix);
    }

    public void loadRowMajor(double[][] matrix) {
        // TODO: replace internal data with new row-major matrix
        SharedVector[] newVectors = new SharedVector[matrix.length];
        for (int i = 0; i < matrix.length; i++) {
            newVectors[i] = new SharedVector(matrix[i], VectorOrientation.ROW_MAJOR);
        }
        vectors = newVectors;
    }

    public void loadColumnMajor(double[][] matrix) {
        // TODO: replace internal data with new column-major matrix
        if (matrix == null || matrix.length == 0 || matrix[0].length == 0) {
            throw new IllegalArgumentException("SharedMatrix Error: Matrix is empty");
        }
        int rows = matrix.length;
        int cols = matrix[0].length;
        SharedVector[] newVectors = new SharedVector[cols];
        for (int j = 0; j < cols; j++) {
            double[] newCol = new double[rows];
            for (int i = 0; i < rows; i++) {
                newCol[i] = matrix[i][j];
            }
            newVectors[j] = new SharedVector(newCol, VectorOrientation.COLUMN_MAJOR);
        }
        this.vectors = newVectors;
    }

    public double[][] readRowMajor() {
        // TODO: return matrix contents as a row-major double[][]
        SharedVector[] activeVectors = this.vectors; // create local reference to avoid case some
                                                     // thread updates the matrix using load while we read

        if (activeVectors == null || activeVectors.length == 0) {
            return new double[0][0];
        }
        // Acquire read locks for all vectors to ensure consistent read
        acquireAllVectorReadLocks(activeVectors);
        try { // uses try-finally to ensure locks are released
            int rows;
            int cols;
            double[][] result;
            // if row-major , read directly
            if (activeVectors[0].getOrientation() == VectorOrientation.ROW_MAJOR) {
                rows = activeVectors.length;
                cols = activeVectors[0].length();
                result = new double[rows][cols];

                for (int i = 0; i < rows; i++) {
                    for (int j = 0; j < cols; j++) {
                        result[i][j] = activeVectors[i].get(j);
                    }
                }
            } else { // if column-major , transpose while reading. does not modify the underlying
                     // vectors
                cols = activeVectors.length;
                rows = activeVectors[0].length();
                result = new double[rows][cols];

                for (int j = 0; j < cols; j++) {
                    for (int i = 0; i < rows; i++) {
                        result[i][j] = activeVectors[j].get(i);
                    }
                }
            }
            return result;
        } finally {// Release read locks for all vectors
            releaseAllVectorReadLocks(activeVectors);
        }
    }

    public SharedVector get(int index) {
        // TODO: return vector at index
        if (index < 0 || index >= vectors.length) {
            throw new IllegalArgumentException("Index out of bounds");
        }
        if (vectors == null) {
            throw new IllegalStateException("Matrix is empty");
        }
        return vectors[index];
    }

    public int length() {
        // TODO: return number of stored vectors
        return vectors.length;
    }

    public VectorOrientation getOrientation() {
        // TODO: return orientation
        if (vectors.length == 0 || vectors == null) {
            throw new IllegalStateException("Matrix is empty");
        }
        return vectors[0].getOrientation();
    }

    private void acquireAllVectorReadLocks(SharedVector[] vecs) {
        // TODO: acquire read lock for each vector
        // read lock cannot cause deadlock , the order does not matter.
        for (int i = 0; i < vecs.length; i++) {
            vecs[i].readLock();
        }
    }

    private void releaseAllVectorReadLocks(SharedVector[] vecs) {
        // TODO: release read locks
        // release in reverse order for cleanliness
        for (int i = vecs.length - 1; i >= 0; i--) {
            vecs[i].readUnlock();
        }
    }

    private void acquireAllVectorWriteLocks(SharedVector[] vecs) {
        // TODO: acquire write lock for each vector
        // acquire in order to prevent deadlock
        for (int i = 0; i < vecs.length; i++) {
            vecs[i].writeLock();
        }
    }

    private void releaseAllVectorWriteLocks(SharedVector[] vecs) {
        // TODO: release write locks
        // release in reverse order for cleanliness
        for (int i = vecs.length - 1; i >= 0; i--) {
            vecs[i].writeUnlock();
        }
    }
}
