package com.frontier.core.zone;

import com.frontier.core.zone.ZoneCalculator.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoneCalculatorTest {

    @Test
    void defaultRadiiAndCenterMatchSpec() {
        ZoneCalculator calculator = new ZoneCalculator();
        assertEquals(0.0, calculator.getCenterX());
        assertEquals(0.0, calculator.getCenterZ());
        assertEquals(350.0, calculator.getGreenRadius());
        assertEquals(900.0, calculator.getYellowRadius());
        assertEquals(1600.0, calculator.getRedRadius());
    }

    @Test
    void classifiesAllFourZonesWithDefaultRadii() {
        ZoneCalculator calculator = new ZoneCalculator();

        assertEquals(ZoneType.GREEN, calculator.classify(0.0, 0.0));
        assertEquals(ZoneType.GREEN, calculator.classify(350.0, 0.0));

        assertEquals(ZoneType.YELLOW, calculator.classify(350.001, 0.0));
        assertEquals(ZoneType.YELLOW, calculator.classify(0.0, 900.0));

        assertEquals(ZoneType.RED, calculator.classify(0.0, 900.001));
        assertEquals(ZoneType.RED, calculator.classify(-1600.0, 0.0));

        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(1600.001, 0.0));
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(1200.0, 1200.0));
    }

    @Test
    void classifiesWithCustomCenterAndRadii() {
        ZoneCalculator calculator = new ZoneCalculator(100.0, -200.0, 50.0, 150.0, 300.0);

        assertEquals(ZoneType.GREEN, calculator.classify(130.0, -160.0)); // distance = 50.0
        assertEquals(ZoneType.YELLOW, calculator.classify(200.0, -200.0)); // distance = 100.0
        assertEquals(ZoneType.RED, calculator.classify(100.0, 100.0)); // distance = 300.0
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(100.0, 100.1));
    }

    @Test
    void nonFiniteCoordinatesReturnOutOfBoundsAndNaNDistance() {
        ZoneCalculator calculator = new ZoneCalculator();

        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(Double.NaN, 0.0));
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(0.0, Double.NaN));
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(Double.POSITIVE_INFINITY, 0.0));
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(0.0, Double.NEGATIVE_INFINITY));
        assertTrue(Double.isNaN(calculator.distanceFromCenter(Double.NaN, 10.0)));
    }

    @Test
    void rejectsInvalidCenterOrRadii() {
        assertThrows(IllegalArgumentException.class,
                () -> new ZoneCalculator(Double.NaN, 0.0, 350.0, 900.0, 1600.0));
        assertThrows(IllegalArgumentException.class,
                () -> new ZoneCalculator(0.0, 0.0, 0.0, 900.0, 1600.0));
        assertThrows(IllegalArgumentException.class,
                () -> new ZoneCalculator(0.0, 0.0, 350.0, 350.0, 1600.0));
        assertThrows(IllegalArgumentException.class,
                () -> new ZoneCalculator(0.0, 0.0, 350.0, 900.0, 800.0));
        assertThrows(IllegalArgumentException.class,
                () -> new ZoneCalculator(0.0, 0.0, 350.0, 900.0, Double.POSITIVE_INFINITY));
    }

    @Test
    void exactZoneBoundariesAreInclusiveAndNextRepresentableValuesAdvanceZones() {
        ZoneCalculator calculator = new ZoneCalculator();

        assertEquals(ZoneType.GREEN, calculator.classify(350.0, 0.0));
        assertEquals(ZoneType.YELLOW, calculator.classify(Math.nextUp(350.0), 0.0));
        assertEquals(ZoneType.YELLOW, calculator.classify(900.0, 0.0));
        assertEquals(ZoneType.RED, calculator.classify(Math.nextUp(900.0), 0.0));
        assertEquals(ZoneType.RED, calculator.classify(1600.0, 0.0));
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(Math.nextUp(1600.0), 0.0));
    }

    @Test
    void classifiesNegativeCoordinatesAndOffsetsAroundNonZeroCenter() {
        ZoneCalculator calculator = new ZoneCalculator(-120.0, 75.0, 10.0, 20.0, 30.0);

        assertEquals(ZoneType.GREEN, calculator.classify(-120.0, 65.0));
        assertEquals(ZoneType.YELLOW, calculator.classify(-139.0, 75.0));
        assertEquals(ZoneType.RED, calculator.classify(-120.0, 45.0));
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(-151.0, 75.0));
        assertEquals(30.0, calculator.distanceFromCenter(-120.0, 45.0));
    }

    @Test
    void rejectsNonFiniteCoordinatesAndOverflowedFiniteDifferences() {
        ZoneCalculator calculator = new ZoneCalculator(0.0, 0.0, 350.0, 900.0, 1600.0);

        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(Double.NaN, 0.0));
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(0.0, Double.POSITIVE_INFINITY));
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(Double.NEGATIVE_INFINITY, 0.0));
        assertEquals(ZoneType.OUT_OF_BOUNDS, calculator.classify(Double.MAX_VALUE, Double.MAX_VALUE));
        assertTrue(Double.isNaN(calculator.distanceFromCenter(0.0, Double.NEGATIVE_INFINITY)));
        assertTrue(Double.isInfinite(calculator.distanceFromCenter(Double.MAX_VALUE, Double.MAX_VALUE)));

        assertThrows(IllegalArgumentException.class,
                () -> new ZoneCalculator(Double.POSITIVE_INFINITY, 0.0, 350.0, 900.0, 1600.0));
        assertThrows(IllegalArgumentException.class,
                () -> new ZoneCalculator(0.0, 0.0, Double.NaN, 900.0, 1600.0));
    }
}
