import java.util.Scanner;

class SumWorker extends Thread {
    private long start;
    private long end;
    private long partialSum;

    public SumWorker(long start, long end) {
        this.start = start;
        this.end = end;
        this.partialSum = 0;
    }

    public long getPartialSum() {
        return partialSum;
    }

    @Override
    public void run() {
        for (long i = start; i <= end; i++) {
            partialSum += i;
        }
    }
}

public class ParallelSum {

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        
        System.out.print("Enter N: ");
        long N = sc.nextLong();
        
        System.out.print("Enter number of threads: ");
        int numThreads = sc.nextInt();

        long sequentialTotal = sumSequential(N);
        
        System.out.println("Sequential Total: " + sequentialTotal);

        SumWorker[] workers = new SumWorker[numThreads];
        long chunkSize = N / numThreads;
        long start = 1;

        for (int i = 0; i < numThreads; i++) {
            long end = start + chunkSize - 1;
            
            if (i == numThreads - 1) {
                end = N;
            }

            workers[i] = new SumWorker(start, end);
            workers[i].start();
            
            start = end + 1;
        }

        long parallelTotal = 0;
        try {
            for (SumWorker worker : workers) {
                worker.join();
                parallelTotal += worker.getPartialSum();
            }
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        System.out.println("Parallel Total: " + parallelTotal);

        if (sequentialTotal == parallelTotal) {
            System.out.println("Verification: Totals match");
        } else {
            System.out.println("Verification: Totals do NOT match");
        }
        
        sc.close(); 
    }

    public static long sumSequential(long N) {
        long sum = 0;
        for (long i = 1; i <= N; i++) {
            sum += i;
        }
        return sum;
    }
}