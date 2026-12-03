package mi.istitutotumori.app.service;

import java.util.HashSet;
import java.util.Set;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import mi.istitutotumori.e_crf.sanitize.SanitizerApi;


/**
 * Classe di "aiuto" con metodi statici usati per la gestione dei "user_role":
 * - {@code ArrayNode diffById(ArrayNode, ArrayNode)}
 * - {@code String serializeDiffById(ArrayNode, ArrayNode)}
 */

public class RunnerServiceHelper implements SanitizerApi {

	/**
	 * Metodo per il confronto e la differenza tra 2 ArrayNode, 
	 *   mi serve per upload dei "user_role" mancanti
	 *   rispetto a quelli presenti nel progetto "tools"
	 *   
	 * @param A
	 * @param B
	 * @return ArrayNode
	 */
	public static ArrayNode diffById(ArrayNode A, ArrayNode B) {
	    ArrayNode C = new ObjectMapper().createArrayNode();

	    //Set<Integer> ids = new HashSet<>();
	    Set<String> labels = new HashSet<>();

	    // creo lista role_label presenti nel progetto "reale"
	    for (JsonNode b : B) {
	        //ids.add(a.get("role_label").asInt());
	    	labels.add(b.path("role_label").asText());
	    }

	    // confronto la lista precedente con i role_label presenti in TOOLS
	    // se un role_label è assente lo aggiungo al JsonNode da caricare
	    for (JsonNode a : A) {
	        //int id = b.get("id").asInt();
	    	String label = a.path("role_label").asText();
	    	
	        //if (!ids.contains(id)) {
	    	if (!labels.contains(label)) {
	            C.add(a);
	        }
	    }

	    return C;
	}
	
	
	/**
	 * Segue e competa il metodo "diffById" restituendo una stringa (già serializzata)
	 * da inviare con le API
	 * 
	 * @param A
	 * @param B
	 * @return String send
	 * @throws JsonProcessingException
	 */
	public static String serializeDiffById(ArrayNode A, ArrayNode B) throws JsonProcessingException {
		ArrayNode c = diffById(A, B);
		
		JsonNode root = SanitizerApi.sanitizeForRedcap(c);
				
		// cast
		ArrayNode array = (ArrayNode) root;
		
		for (JsonNode node : array) {
		    ObjectNode obj = (ObjectNode) node;
		    
		    obj.put("unique_role_name", "");
		    
		    // crea oggetto vuoto
		    ObjectNode emptyForms = mapper.createObjectNode();

		    // sostituisce completamente "forms"
		    obj.set("forms", emptyForms);
		    obj.set("forms_export", emptyForms);

		}
		
		String send = mapper.writeValueAsString(array);
		return send;
	}
}
