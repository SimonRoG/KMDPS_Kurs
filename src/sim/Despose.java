package sim;

public class Despose extends Element {

    public Despose() {
        super(0);
        super.setTnext(Double.MAX_VALUE);
    }

    @Override
    public void inAct() {
        super.outAct();
    }
}
