package sim;

public class Process extends Element {

    private int queue;
    private int maxqueue = Integer.MAX_VALUE;
    private int failure;
    private double meanQueue;
    private double meanLoad;
    private int numDevices = 1;
    private double[] deviceTnext = { Double.MAX_VALUE };
    private Element[] nextElements;
    private double[] probabilities;

    public Process(double delay) {
        super(delay);
        super.setTnext(Double.MAX_VALUE);
    }

    public void setNumDevices(int n) {
        numDevices = n;
        deviceTnext = new double[n];
        java.util.Arrays.fill(deviceTnext, Double.MAX_VALUE);
    }

    public void setNextElements(Element[] elements, double[] p) {
        nextElements = elements;
        probabilities = p;
    }

    private Element selectNext() {
        if (nextElements == null) return super.getNextElement();
        double r = Math.random();
        double cumulative = 0;
        for (int i = 0; i < probabilities.length - 1; i++) {
            cumulative += probabilities[i];
            if (r < cumulative) return nextElements[i];
        }
        return nextElements[nextElements.length - 1];
    }

    private void updateTnext() {
        double min = Double.MAX_VALUE;
        int busy = 0;
        for (double t : deviceTnext) {
            if (t < min) min = t;
            if (t != Double.MAX_VALUE) busy++;
        }
        super.setTnext(min);
        super.setState(busy);
    }

    @Override
    public void inAct() {
        for (int i = 0; i < numDevices; i++) {
            if (deviceTnext[i] == Double.MAX_VALUE) {
                deviceTnext[i] = super.getTcurr() + super.getDelay();
                updateTnext();
                return;
            }
        }
        if (queue < maxqueue) queue++;
        else failure++;
    }

    @Override
    public void outAct() {
        super.outAct();
        int idx = 0;
        for (int i = 1; i < numDevices; i++) {
            if (deviceTnext[i] < deviceTnext[idx]) idx = i;
        }
        deviceTnext[idx] = Double.MAX_VALUE;
        if (queue > 0) {
            queue--;
            deviceTnext[idx] = super.getTcurr() + super.getDelay();
        }
        updateTnext();
        Element next = selectNext();
        if (next != null) next.inAct();
    }

    @Override
    public void doStatistics(double delta) {
        meanQueue += queue * delta;
        meanLoad += super.getState() * delta;
    }

    @Override
    public void printInfo() {
        super.printInfo();
        System.out.println("failure = " + failure);
    }

    public int getFailure() {
        return failure;
    }

    public int getQueue() {
        return queue;
    }

    public void setQueue(int queue) {
        this.queue = queue;
    }

    public int getMaxqueue() {
        return maxqueue;
    }

    public void setMaxqueue(int maxqueue) {
        this.maxqueue = maxqueue;
    }

    public double getMeanQueue() {
        return meanQueue;
    }

    public double getMeanLoad() {
        return meanLoad;
    }

    public int getNumDevices() {
        return numDevices;
    }
}
