package com.blockdrones;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UseGestureTest {
    @Test void tapDoubleHoldAndCancellation() {
        var gesture = new UseGesture(250, 450);
        assertEquals(0, gesture.press(1));
        assertEquals(0, gesture.release(10));
        assertEquals(0, gesture.poll(259));
        assertEquals(SquadCommand.TAP, gesture.poll(260));
        assertEquals(0, gesture.poll(261));
        gesture.press(300);
        gesture.release(340);
        assertEquals(SquadCommand.DOUBLE, gesture.press(500));
        assertEquals(0, gesture.release(550));
        assertEquals(0, gesture.poll(900));
        gesture.press(1000);
        assertEquals(0, gesture.poll(1449));
        assertEquals(SquadCommand.HOLD, gesture.poll(1450));
        assertEquals(0, gesture.poll(2000));
        assertEquals(0, gesture.release(2200));
        gesture.press(2500);
        gesture.reset();
        assertEquals(0, gesture.poll(3000));
    }
}
