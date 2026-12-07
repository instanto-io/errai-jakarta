package javax.annotation;
import java.lang.annotation.Retention;
import static java.lang.annotation.RetentionPolicy.RUNTIME;
import javax.annotation.meta.When;
@Retention(RUNTIME)
public @interface Nonnull {
    When when() default When.ALWAYS;
}
