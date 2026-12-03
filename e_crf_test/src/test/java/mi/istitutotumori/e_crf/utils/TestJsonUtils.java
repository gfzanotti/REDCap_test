package mi.istitutotumori.e_crf.utils;

import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.junit.jupiter.api.Test;

public class TestJsonUtils {

    @Test
    public void testConvert() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode node = mapper.createObjectNode();
        ((ObjectNode) node).put("key", "value");

        JsonNode convertedNode = JsonUtils.convert(node);
        assertEquals("value", convertedNode.get("key").asText());
    }
}