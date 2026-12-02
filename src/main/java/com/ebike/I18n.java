package com.ebike;

import java.text.MessageFormat;
import java.util.*;

public final class I18n {
    private Locale locale;
    private ResourceBundle bundle;
    public I18n(String language) { set(language); }
    public void set(String language) {
        locale="en".equalsIgnoreCase(language)?Locale.ENGLISH:Locale.SIMPLIFIED_CHINESE;
        bundle=ResourceBundle.getBundle("messages",locale);
    }
    public void toggle() { set(locale.getLanguage().equals("en")?"zh":"en"); }
    public String text(String key,Object... args) {
        return new MessageFormat(bundle.getString(key),locale).format(args);
    }
}
