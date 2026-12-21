package ca.pgon.chaincommander.configurators;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ca.pgon.chaincommander.configurators.exceptions.BadArgumentsException;

public class ArgumentsConfiguratorTest {

    private ArgumentsConfigurator argumentsConfigurator;
    private Map<String, String> configMap;

    @BeforeEach
    public void setUp() {
        argumentsConfigurator = new ArgumentsConfigurator();
        configMap = new HashMap<>();
    }

    @Test
    public void testGet100Percent() {
        String[] someArgs = new String[] { "a" };
        argumentsConfigurator.setArgs(someArgs);
        Assertions.assertArrayEquals(someArgs, argumentsConfigurator.getArgs());
        argumentsConfigurator.configure(null);
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureNothing() {
        argumentsConfigurator.configure(configMap);
        Assertions.assertFalse(ConfigManager.validateAllConfigured(configMap));
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureUnknown() {
        Assertions.assertThrows(BadArgumentsException.class, () -> {
            argumentsConfigurator.setArgs(new String[] { "-unknown" });
            argumentsConfigurator.configure(configMap);
        });
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureNotStartingWithDash() {
        Assertions.assertThrows(BadArgumentsException.class, () -> {
            argumentsConfigurator.setArgs(new String[] { "unknown" });
            argumentsConfigurator.configure(configMap);
        });
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureMasterComplete() {
        argumentsConfigurator.setArgs(new String[] { "-m", "-p", "1234" });
        argumentsConfigurator.configure(configMap);
        Assertions.assertTrue(ConfigManager.validateAllConfigured(configMap));
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureSlaveIncomplete() {
        argumentsConfigurator.setArgs(new String[] { "-s" });
        argumentsConfigurator.configure(configMap);
        Assertions.assertFalse(ConfigManager.validateAllConfigured(configMap));
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureSlaveMissingHost() {
        Assertions.assertThrows(BadArgumentsException.class, () -> {
            argumentsConfigurator.setArgs(new String[] { "-s", "-h" });
            argumentsConfigurator.configure(configMap);
        });
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureSlaveMissingPort() {
        Assertions.assertThrows(BadArgumentsException.class, () -> {
            argumentsConfigurator.setArgs(new String[] { "-s", "-h", "127.0.0.1:1234", "-p" });
            argumentsConfigurator.configure(configMap);
            Assertions.assertTrue(ConfigManager.validateAllConfigured(configMap));
        });
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureSlaveBadHostArguments() {
        Assertions.assertThrows(BadArgumentsException.class, () -> {
            argumentsConfigurator.setArgs(new String[] { "-h", "-s" });
            argumentsConfigurator.configure(configMap);
        });
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureSlaveBadPortArguments() {
        Assertions.assertThrows(BadArgumentsException.class, () -> {
            argumentsConfigurator.setArgs(new String[] { "-s", "-h", "127.0.0.1:1234", "-p", "-missing" });
            argumentsConfigurator.configure(configMap);
        });
    }

    /**
     * Test method for {@link ca.pgon.chaincommander.configurators.ArgumentsConfigurator#configure(java.util.Map)} .
     */
    @Test
    public void testConfigureSlaveComplete() {
        argumentsConfigurator.setArgs(new String[] { "-s", "-h", "127.0.0.1:1234", "-p", "1234" });
        argumentsConfigurator.configure(configMap);
        Assertions.assertTrue(ConfigManager.validateAllConfigured(configMap));
    }

}
