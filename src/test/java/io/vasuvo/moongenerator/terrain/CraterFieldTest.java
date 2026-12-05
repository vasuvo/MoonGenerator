package io.vasuvo.moongenerator.terrain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraterFieldTest {

    @Test
    void profileHasBowlRimAndFlatEdge() {
        CraterField.Crater crater = new CraterField.Crater(0, 0, 40, 10);
        assertEquals(-10, crater.offsetAt(0), 1e-9, "centre is one depth down");
        assertEquals(0, crater.offsetAt(40), 1e-9, "outer radius is level with the ground");
        assertEquals(0, crater.offsetAt(55), 1e-9, "no effect outside the radius");
        double rim = crater.offsetAt(crater.rimDistance());
        assertTrue(rim > 4 && rim < 5.5, "rim peaks near 0.47 * depth, got " + rim);
        assertTrue(crater.offsetAt(crater.rimDistance() - 3) < rim);
        assertTrue(crater.offsetAt(crater.rimDistance() + 3) < rim);
    }

    @Test
    void sameSeedGivesSameCraters() {
        CraterField a = new CraterField(42, 96, 0.5, 8, 72);
        CraterField b = new CraterField(42, 96, 0.5, 8, 72);
        for (int cx = -5; cx <= 5; cx++) {
            for (int cz = -5; cz <= 5; cz++) {
                assertEquals(a.craterInCell(cx, cz), b.craterInCell(cx, cz));
            }
        }
    }

    @Test
    void chanceControlsHowManyCellsHaveCraters() {
        CraterField never = new CraterField(1, 96, 0.0, 8, 72);
        CraterField always = new CraterField(1, 96, 1.0, 8, 72);
        for (int c = -20; c <= 20; c++) {
            assertNull(never.craterInCell(c, -c));
            assertNotNull(always.craterInCell(c, -c));
        }
    }

    @Test
    void cratersStayInsideTheirCellAndSizeRange() {
        CraterField field = new CraterField(7, 96, 1.0, 8, 72);
        for (int cx = -10; cx <= 10; cx++) {
            for (int cz = -10; cz <= 10; cz++) {
                CraterField.Crater crater = field.craterInCell(cx, cz);
                assertEquals(cx, Math.floorDiv(crater.x(), 96));
                assertEquals(cz, Math.floorDiv(crater.z(), 96));
                assertTrue(crater.radius() >= 8 && crater.radius() <= 72);
                assertEquals(crater.radius() / 4, crater.depth(), 1e-9);
            }
        }
    }

    @Test
    void nearbyCratersIncludeEveryCraterThatReaches() {
        CraterField field = new CraterField(99, 96, 1.0, 8, 72);
        // Brute force: every crater in a wide window that touches the chunk must be returned.
        List<CraterField.Crater> near = field.cratersNear(0, 0, 15, 15);
        for (int cx = -3; cx <= 3; cx++) {
            for (int cz = -3; cz <= 3; cz++) {
                CraterField.Crater crater = field.craterInCell(cx, cz);
                boolean touches = false;
                for (int x = 0; x < 16 && !touches; x++) {
                    for (int z = 0; z < 16 && !touches; z++) {
                        touches = Math.hypot(x - crater.x(), z - crater.z()) < crater.radius();
                    }
                }
                if (touches) {
                    assertTrue(near.contains(crater), "missing " + crater);
                }
            }
        }
    }

    @Test
    void sampleOutsideAllCratersIsNone() {
        CraterField.Crater crater = new CraterField.Crater(0, 0, 20, 5);
        assertEquals(CraterField.Sample.NONE, CraterField.sample(List.of(crater), 100, 100));
        CraterField.Sample centre = CraterField.sample(List.of(crater), 0, 0);
        assertEquals(1.0, centre.bowl(), 1e-9);
        assertEquals(1.0, centre.ejecta(), 1e-9);
        assertFalse(centre.offset() >= 0);
    }
}
