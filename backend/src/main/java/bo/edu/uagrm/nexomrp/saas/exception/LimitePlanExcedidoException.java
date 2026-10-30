package bo.edu.uagrm.nexomrp.saas.exception;

public class LimitePlanExcedidoException extends RuntimeException {

    private final String recurso;
    private final int limite;
    private final long actual;

    public LimitePlanExcedidoException(String recurso, int limite, long actual, String message) {
        super(message);
        this.recurso = recurso;
        this.limite = limite;
        this.actual = actual;
    }

    public String getRecurso() {
        return recurso;
    }

    public int getLimite() {
        return limite;
    }

    public long getActual() {
        return actual;
    }
}
