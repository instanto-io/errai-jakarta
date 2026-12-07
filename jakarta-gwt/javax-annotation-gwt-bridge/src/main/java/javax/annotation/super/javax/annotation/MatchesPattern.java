package javax.annotation;
import java.lang.annotation.Retention;
import static java.lang.annotation.RetentionPolicy.RUNTIME;
@Retention(RUNTIME)
public @interface MatchesPattern {
  String value();
  int flags() default 0;
}
