package ap.todo.server.view;

/** Simple result wrapper with message for errors. */
public final class Result<T> {
    public final boolean ok;
    public final T data;
    public final String error;
    private Result(boolean ok, T data, String error) { this.ok = ok; this.data = data; this.error = error; }
    public static <T> Result<T> ok(T data)      { return new Result<>(true, data, null); }
    public static <T> Result<T> err(String msg) { return new Result<>(false, null, msg); }
}