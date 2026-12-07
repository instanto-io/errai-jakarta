package javax.annotation;
import java.lang.annotation.Retention;
import static java.lang.annotation.RetentionPolicy.RUNTIME;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.*;

@Retention(RUNTIME)
@Target({METHOD, FIELD, PARAMETER})
public @interface RegEx {
    String value() default "";
}
