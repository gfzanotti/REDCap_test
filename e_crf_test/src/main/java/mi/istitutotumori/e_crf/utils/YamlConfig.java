package mi.istitutotumori.e_crf.utils;

import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

public class YamlConfig {

    private static final String CONFIG_DIR = "file_di_servizio";
    private static final String CONFIG_FILE = "config.yml";

    private static final String KEY_SURVEY_NON_ATTIVE = "survey_NON_attive";
    private static final String KEY_PROGETTI_API = "progetti_api";
    private static final String KEY_PROGETTI_PROTETTI = "progetti_protetti";
    private static final String KEY_PROGETTO_DEFAULT = "progetto_default";
    private static final String KEY_REDCAP_API_URL = "redcap_api_url";

    /** Nomi dei progetti REDCap (chiavi della sezione "progetti_api" di config.yml) */
    //public static final String PROGETTO_SURVEY = "TEST_Survey";
    //public static final String PROGETTO_ECRF_TOOLS = "TEST_Tools";
    public static final String PROGETTO_SURVEY = "Survey produzione";
    public static final String PROGETTO_ECRF_TOOLS = "Tools produzione";

    private static Path defaultConfigPath() {
        Path baseDir = Paths.get(System.getProperty("user.dir"));
        return baseDir.resolve(CONFIG_DIR).resolve(CONFIG_FILE);
    }

    private static Map<String, Object> loadConfig() {
        return loadConfig(defaultConfigPath());
    }

    private static Map<String, Object> loadConfig(Path configPath) {
        Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));

        try (InputStream input = new FileInputStream(configPath.toFile())) {
            Map<String, Object> config = yaml.load(input);
            return config != null ? config : Collections.emptyMap();
        } catch (Exception e) {
            throw new RuntimeException("Errore durante la lettura del file YAML", e);
        }
    }

    public static Set<String> getSurveyNonAttive() {
        return getSurveyNonAttive(defaultConfigPath());
    }

    /** Come {@link #getSurveyNonAttive()} ma leggendo il file indicato. */
    @SuppressWarnings("unchecked")
    public static Set<String> getSurveyNonAttive(Path configPath) {
        List<String> surveys = (List<String>) loadConfig(configPath).get(KEY_SURVEY_NON_ATTIVE);
        if (surveys == null) {
            return Collections.emptySet();
        }
        return new HashSet<>(surveys);
    }

    /**
     * Restituisce il token API del progetto indicato dal nome (chiave di "progetti_api").
     */
    public static String getToken(String nomeProgetto) {
        return tokenFrom(loadConfig(), nomeProgetto);
    }

    /** Valore di una chiave scalare di config.yml, {@code null} se assente. */
    public static String getString(String key) {
        Object value = loadConfig().get(key);
        return value != null ? value.toString() : null;
    }

    /** Valori di una lista di config.yml, lista vuota se assente. */
    @SuppressWarnings("unchecked")
    public static List<String> getStringList(String key) {
        Object value = loadConfig().get(key);
        if (!(value instanceof List)) {
            return Collections.emptyList();
        }
        List<String> result = new java.util.ArrayList<>();
        for (Object item : (List<Object>) value) {
            result.add(item.toString());
        }
        return result;
    }

    /** Nome del progetto usato di default quando il token non è valorizzato. */
    public static String getProgettoDefault() {
        return (String) loadConfig().get(KEY_PROGETTO_DEFAULT);
    }

    /**
     * URL dell'endpoint REDCap API (chiave "redcap_api_url" di config.yml).
     * @return URL configurata, oppure {@code null} se la chiave non è presente
     */
    public static String getApiUrl() {
        Object url = loadConfig().get(KEY_REDCAP_API_URL);
        return url != null ? url.toString() : null;
    }

    /**
     * Restituisce i token dei progetti "protetti" (elencati in "progetti_protetti"),
     * più la stringa vuota.
     */
    @SuppressWarnings("unchecked")
    public static Set<String> getTokenProgettiProtetti() {
        Map<String, Object> config = loadConfig();
        Set<String> tokens = new HashSet<>();
        tokens.add("");
        List<String> nomi = (List<String>) config.get(KEY_PROGETTI_PROTETTI);
        if (nomi != null) {
            for (String nome : nomi) {
                tokens.add(tokenFrom(config, nome));
            }
        }
        return tokens;
    }

    @SuppressWarnings("unchecked")
    private static String tokenFrom(Map<String, Object> config, String nomeProgetto) {
        Map<String, Object> progetti = (Map<String, Object>) config.get(KEY_PROGETTI_API);
        Object progetto = progetti != null ? progetti.get(nomeProgetto) : null;
        if (!(progetto instanceof Map)) {
            throw new IllegalArgumentException("Progetto API non trovato in config.yml: " + nomeProgetto);
        }
        Object token = ((Map<String, Object>) progetto).get("token");
        if (token == null) {
            throw new IllegalArgumentException("Token mancante in config.yml per il progetto: " + nomeProgetto);
        }
        return token.toString();
    }
}