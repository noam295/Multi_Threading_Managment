package memory;

import java.util.concurrent.locks.ReadWriteLock;

public class SharedVector {

    private double[] vector;
    private VectorOrientation orientation;
    private ReadWriteLock lock = new java.util.concurrent.locks.ReentrantReadWriteLock();

    public SharedVector(double[] vector, VectorOrientation orientation) {
        // TODO: store vector data and its orientation
        if (vector == null || orientation == null) {
            throw new IllegalArgumentException("Vector or orientation cannot be null");
        }
        this.vector = vector;
        this.orientation = orientation;
    }

    public double get(int index) {
        // TODO: return element at index (read-locked)
        // validate index
        if (vector == null) {
            throw new IllegalArgumentException("Vector is null");
        }
        if (index < 0 || index >= vector.length) {
            throw new IllegalArgumentException("Index out of bounds");
        }

        readLock();// acquire read lock - safe to read
        try {// use try-finally to ensure lock is released
            return vector[index];
        } finally {
            readUnlock();
        }
    }

    public int length() {
        // TODO: return vector length
        if (vector == null) {
            throw new IllegalArgumentException("Vector is null");
        }
        readLock(); // acquire read lock - safe to read
        try { // use try-finally to ensure lock is released
            return vector.length;
        } finally {
            readUnlock();
        }
    }

    public VectorOrientation getOrientation() {
        // TODO: return vector orientation
        // validate state to prevent NPE
        if (vector == null) {
            throw new IllegalArgumentException("Vector is null");
        }
        readLock(); // acquire read lock - safe to read
        try { // use try-finally to ensure lock is released
            return orientation;
        } finally {
            readUnlock();
        }
    }

    public void writeLock() {
        // TODO: acquire write lock
        lock.writeLock().lock();

    }

    public void writeUnlock() {
        // TODO: release write lock
        lock.writeLock().unlock();
    }

    public void readLock() {
        // TODO: acquire read lock
        lock.readLock().lock();
    }

    public void readUnlock() {
        // TODO: release read lock
        lock.readLock().unlock();
    }

    public void transpose() {
        // TODO: transpose vector
        // validate state
        if (vector == null) {
            throw new IllegalArgumentException("Cannot transpose a null vector");
        }
        writeLock();// acquire write lock - modifying state
        try {   // use try-finally to ensure lock is released
            // flip orientation
            if (orientation == VectorOrientation.ROW_MAJOR) {
                orientation = VectorOrientation.COLUMN_MAJOR;
            } else {
                orientation = VectorOrientation.ROW_MAJOR;
            }
        } finally {
            writeUnlock();
        }
    }

    public void add(SharedVector other) {
        // TODO: add two vectors
        if (this.length() != other.length()) {
            throw new IllegalArgumentException("Vectors must be of the same length to add");
        }
        
        writeLock();// acquire write lock - modifying state
        other.readLock(); // acquire read lock on other - reading state
        try { // use try-finally to ensure locks are released
            for (int i = 0; i < vector.length; i++) {
                vector[i] += other.vector[i];
            }
        } finally {
            other.readUnlock();
            writeUnlock();
        }
    }

    public void negate() {
        // TODO: negate vector
        if (vector == null) {
            throw new IllegalArgumentException("Cannot transpose a null vector");
        }
        writeLock(); // acquire write lock - modifying state
        try {
            for (int i = 0; i < vector.length; i++) {
                vector[i] = vector[i] * -1;
            }
        } finally {
            writeUnlock();
        }
    }

    public double dot(SharedVector other) {
        // TODO: compute dot product (row · column)
        // validate dimensions and orientations
        if (this.length() != other.length()) {
            throw new IllegalArgumentException("Vectors must be of the same length to compute dot product");
        }
        if (this == null || other == null) {
            throw new IllegalArgumentException("Cannot compute dot product with null vector");
        }
        if (this == other) {
            throw new IllegalArgumentException("Cannot compute dot product on the same vector");
        }
        //read locks for both vectors because we are only reading their data - no modification func
        readLock();
        other.readLock();
        try {
            double result = 0;
            for (int i = 0; i < vector.length; i++) {
                result = result + (vector[i] * other.vector[i]);
            }
            return result; // return computed dot product
        } finally {
            other.readUnlock();
            readUnlock();
        }
    }

    public void vecMatMul(SharedMatrix matrix) { // this function assumes the matrix is a column-major matrix, vector is
                                                 // a row vector
                                                 // && no one else is modifying the matrix during this operation
        // TODO: compute row-vector × matrix
        // validate orientations
        if (this == null || matrix == null) {
            throw new IllegalArgumentException("Cannot perform vecMatMul with null vector or matrix");
        }
        if (matrix.getOrientation() != VectorOrientation.COLUMN_MAJOR) {
            throw new IllegalArgumentException("vecMatMul requires column-major matrix");
        }
        if (this.getOrientation() != VectorOrientation.ROW_MAJOR) {
            throw new IllegalArgumentException("vecMatMul requires row-major vector");
        }
        //compute multiplication
        double[] temp = new double[matrix.length()];
        for (int i = 0; i < matrix.length(); i++) {
            temp[i] = this.dot(matrix.get(i));
        }
        //update vector data
        this.writeLock(); // acquire write lock - modifying state
        try { // use try-finally to ensure lock is released
            this.vector = temp;
        } finally {
            this.writeUnlock();
        }
    }
}
