package com.railway.model;

import com.railway.exception.ValidationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JourneySegmentTest {

    @Test
    void journeyFromStop1To4CoversHops1To3() {
        JourneySegment segment = new JourneySegment(1, 4);

        assertEquals(1, segment.firstHop());
        assertEquals(3, segment.lastHop());
        assertEquals(3, segment.hopCount());
    }

    @Test
    void destinationBeforeSourceIsRejected() {
        assertThrows(ValidationException.class, () -> new JourneySegment(3, 2));
    }

    @Test
    void sameSourceAndDestinationIsRejected() {
        assertThrows(ValidationException.class, () -> new JourneySegment(2, 2));
    }
}
