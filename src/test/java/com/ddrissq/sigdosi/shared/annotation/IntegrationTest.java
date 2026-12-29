package com.ddrissq.sigdosi.shared.annotation;

import com.ddrissq.sigdosi.TestcontainersConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.lang.annotation.*;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
// The token cleanup jobs are off so that they cannot delete rows a test expired on purpose.
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "auth.flow-token.cleanup=-",
                "auth.password-token.cleanup=-",
                "auth.refresh-token.cleanup=-"
        })
@Import(value = TestcontainersConfiguration.class)
public @interface IntegrationTest {
}
