package jakarta.persistence;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME)
public @interface GeneratedValue { jakarta.persistence.GenerationType strategy() default jakarta.persistence.GenerationType.AUTO; }
