package mi.istitutotumori.process;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import mi.istitutotumori.e_crf.utils.YamlConfig;
import java.nio.file.*;
import java.io.IOException;

/*
 * public class YamlConfigTest {
 * 
 * @Test void testGetSurveyNonAttive_ok() { Set<String> result =
 * YamlConfig.getSurveyNonAttive();
 * 
 * assertNotNull(result); assertEquals(4, result.size());
 * 
 * assertTrue(result.contains("survey_introduzione"));
 * assertTrue(result.contains("survey_registration"));
 * assertTrue(result.contains("survey_randomization"));
 * assertTrue(result.contains("survey_utenti")); } }
 */

/*
 * Il test usa un file config.yml TEMPORANEO: non deve mai sovrascrivere
 * file_di_servizio/config.yml reale (contiene token e survey non attive).
 */
public class YamlConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void testGetSurveyNonAttive_ok() throws IOException {
        Path configFile = tempDir.resolve("config.yml");
        String yaml =
                "survey_NON_attive:\n" +
                "  - survey_introduzione\n" +
                "  - survey_registration\n" +
                "  - survey_randomization\n" +
                "  - survey_utenti\n";
        Files.writeString(configFile, yaml);

        Set<String> result = YamlConfig.getSurveyNonAttive(configFile);

        assertNotNull(result);
        assertEquals(4, result.size());

        assertTrue(result.contains("survey_introduzione"));
        assertTrue(result.contains("survey_registration"));
        assertTrue(result.contains("survey_randomization"));
        assertTrue(result.contains("survey_utenti"));
    }
}

