package mi.istitutotumori.app;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

/**
 * Test unitari per {@link VersionUtil}: verifica che {@link VersionUtil#getVersion()}
 * restituisca sempre un valore non nullo e non vuoto, sia quando il file
 * {@code pom.properties} è presente nel classpath (jar pacchettizzato), sia quando è
 * assente (esecuzione da IDE/test, in cui ci si aspetta il valore di default {@code "dev"}).
 */
class VersionUtilTest {

    @Test
    void getVersion_nonRestituisceMaiNullONeVuoto() {
        String version = VersionUtil.getVersion();

        assertNotNull(version, "getVersion() non deve mai restituire null");
        assertFalse(version.isBlank(), "getVersion() non deve mai restituire una stringa vuota");
    }
}
