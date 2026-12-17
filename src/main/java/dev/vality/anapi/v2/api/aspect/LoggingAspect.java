package dev.vality.anapi.v2.api.aspect;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.CodeSignature;
import org.springframework.stereotype.Component;

import java.util.Set;

@Aspect
@Slf4j
@Component
public class LoggingAspect {
    private static final String NAME_VALUE_DELIMITER = "=";
    private static final String PARAMETER_DELIMITER = ", ";
    private static final String MASK = "***";
    private static final Set<String> SENSITIVE_PARAMETERS = Set.of(
            "payerEmail", "payerIP", "payerFingerprint", "customerID",
            "first6", "last4", "rrn", "approvalCode");

    @Pointcut("within(dev.vality.anapi.v2.api..*) && within(*..*DelegateService)")
    public void isApiDelegateServiceClass() {
    }

    @Pointcut("execution(public * *(..))")
    public void isPublic() {
    }

    @Before("isApiDelegateServiceClass() && isPublic()")
    public void logMethod(JoinPoint joinPoint) {
        log.info("-> Req: {}", getParameters(joinPoint));
    }

    private String getParameters(JoinPoint joinPoint) {
        CodeSignature signature = (CodeSignature) joinPoint.getSignature();
        String[] parameterNames = signature.getParameterNames();
        StringBuilder stringBuilder = new StringBuilder();
        for (int i = 0; i < parameterNames.length; i++) {
            stringBuilder.append(parameterNames[i]).append(NAME_VALUE_DELIMITER)
                    .append(maskIfSensitive(parameterNames[i], joinPoint.getArgs()[i]))
                    .append(PARAMETER_DELIMITER);
        }
        return stringBuilder.substring(0, stringBuilder.length() - PARAMETER_DELIMITER.length());
    }

    private static Object maskIfSensitive(String name, Object value) {
        return value != null && SENSITIVE_PARAMETERS.contains(name) ? MASK : value;
    }
}
