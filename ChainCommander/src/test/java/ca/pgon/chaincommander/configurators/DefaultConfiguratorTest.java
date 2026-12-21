package ca.pgon.chaincommander.configurators;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * @author user
 * 
 */
public class DefaultConfiguratorTest {

    /**
     * The defaults must be sufficient to run.
     */
    @Test
    public void testMustBeComplete() {
        Map<String, String> configMap = new HashMap<>();
        DefaultConfigurator defaultConfigurator = new DefaultConfigurator();
        defaultConfigurator.configure(configMap);

        Assertions.assertTrue(ConfigManager.validateAllConfigured(configMap));
    }

}
