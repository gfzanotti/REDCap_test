package mi.istitutotumori.e_crf.labutils;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

public class TestConstData {

	@Test
    public void testGetConstants() {
        ConstData constData = new ConstData();
        assertNotNull(constData.getConstants());
    }

    @Test
    public void testGetColNameFields() {
        ConstData constData = new ConstData();
        List<String> colNameFields = constData.getColNameFields();
        assertNotNull(colNameFields);
        assertFalse(colNameFields.isEmpty());
    }
}