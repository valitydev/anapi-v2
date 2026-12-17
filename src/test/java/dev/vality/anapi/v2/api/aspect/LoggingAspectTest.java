package dev.vality.anapi.v2.api.aspect;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.CodeSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoggingAspectTest {

    private final Logger logger = (Logger) LoggerFactory.getLogger(LoggingAspect.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void setUp() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
    }

    @Test
    void masksPayerDataAndKeepsOtherParameters() {
        var signature = mock(CodeSignature.class);
        when(signature.getParameterNames()).thenReturn(new String[] {
                "partyID", "payerEmail", "payerIP", "payerFingerprint", "customerID",
                "first6", "last4", "rrn", "approvalCode", "invoiceID", "externalID"});
        var joinPoint = mock(JoinPoint.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.getArgs()).thenReturn(new Object[] {
                "party-1", "payer@example.com", "10.0.0.1", "fp-123", "cust-1",
                "424242", "4242", "123456789012", "A1B2C3", "inv-1", null});

        new LoggingAspect().logMethod(joinPoint);

        assertEquals(1, appender.list.size());
        String message = appender.list.getFirst().getFormattedMessage();
        assertEquals("-> Req: partyID=party-1, payerEmail=***, payerIP=***, payerFingerprint=***, " +
                "customerID=***, first6=***, last4=***, rrn=***, approvalCode=***, " +
                "invoiceID=inv-1, externalID=null", message);
        assertFalse(message.contains("payer@example.com"));
        assertTrue(message.contains("invoiceID=inv-1"));
    }
}
