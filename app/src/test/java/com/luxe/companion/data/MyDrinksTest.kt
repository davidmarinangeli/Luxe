package com.luxe.companion.data

import com.luxe.companion.data.machine.Froth
import com.luxe.companion.data.machine.MyDrink
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.data.machine.MyStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class MyDrinksTest {
    private val latte = MyDrink("my_a", "Vanilla oat latte", "espresso_double", 180, Froth.STEAMED, inCup = "1 tsp vanilla", finish = "Cinnamon")
    private val iced = MyDrink("my_b", "Iced latte", "espresso_double", 160, null, ice = true)

    @Test fun roundTrip() {
        assertEquals(latte, MyDrinks.decode(latte.id, MyDrinks.encode(latte)))
        assertEquals(iced, MyDrinks.decode(iced.id, MyDrinks.encode(iced)))
    }

    @Test fun badJsonIsSkipped() {
        assertEquals(null, MyDrinks.decode("my_x", "{not json"))
    }

    @Test fun frothedDrinkBrewsThenFroths() {
        val s = MyDrinks.steps(latte)
        assertTrue(s.indexOf(MyStep.BREW) < s.indexOf(MyStep.FROTH))
        assertTrue(MyStep.FINISH in s)
    }

    @Test fun icedColdMilkGoesFirst() {
        val s = MyDrinks.steps(iced)
        assertTrue(s.indexOf(MyStep.COLD_MILK_FIRST) < s.indexOf(MyStep.BREW))
        assertFalse(MyStep.FROTH in s)
    }

    @Test fun needsNameAndSomething() {
        assertFalse(MyDrinks.valid(latte.copy(name = " ")))
        assertFalse(MyDrinks.valid(latte.copy(base = null, milkMl = 0, froth = null)))
        assertTrue(MyDrinks.valid(latte))
    }
}
