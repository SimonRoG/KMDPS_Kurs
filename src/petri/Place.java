package petri;

public class Place {
    public final String name;
    public int mark;
    private double acc;

    public Place(String name, int mark) {
        this.name = name;
        this.mark = mark;
    }

    public void doStatistics(double dt) {
        acc += mark * dt;
    }

    public double getMean(double timeMod) {
        return acc / timeMod;
    }
}
