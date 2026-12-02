package com.ebike;

/** Expected validation/business error; UI translates the message key. */
public class AppException extends RuntimeException {
    private final String key;
    private final Object[] arguments;
    public AppException(String key, Object... arguments) {
        super(key);
        this.key = key;
        this.arguments = arguments.clone();
    }
    public String key() { return key; }
    public Object[] arguments() { return arguments.clone(); }
}
