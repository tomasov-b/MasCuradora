package com.example.mascuradora

import com.example.mascuradora.domain.DrinkEntry
import com.example.mascuradora.domain.PriceMode
import com.example.mascuradora.domain.calculate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrinkCalculationTest {
    @Test
    fun bottleUsesPureAlcoholVolumeForPrice() {
        val result = DrinkEntry(
            id = 1,
            volumeMl = "700",
            alcoholPercent = "35",
            quantity = "1",
            priceClp = "6000"
        ).calculate()!!

        assertEquals(245.0, result.pureAlcoholMl, 0.0)
        assertEquals(6000L, result.totalPriceClp)
        assertEquals(6000.0 / 245.0, result.clpPerMlAlcohol, 0.000001)
    }

    @Test
    fun totalPackPriceUsesPackVolumeAndPurchasePrice() {
        val result = DrinkEntry(
            id = 1,
            volumeMl = "355",
            alcoholPercent = "5,0",
            quantity = "6",
            priceClp = "5400"
        ).calculate()!!

        assertEquals(2130.0, result.totalVolumeMl, 0.0)
        assertEquals(106.5, result.pureAlcoholMl, 0.0)
        assertEquals(5400L, result.totalPriceClp)
        assertEquals(5400.0 / 106.5, result.clpPerMlAlcohol, 0.000001)
    }

    @Test
    fun unitPackPriceIsMultipliedByQuantity() {
        val result = DrinkEntry(
            id = 1,
            volumeMl = "355",
            alcoholPercent = "5",
            quantity = "6",
            priceMode = PriceMode.UNIT,
            priceClp = "900"
        ).calculate()!!

        assertEquals(5400L, result.totalPriceClp)
        assertEquals(5400.0 / 106.5, result.clpPerMlAlcohol, 0.000001)
    }

    @Test
    fun invalidOrZeroInputsAreNotCompared() {
        assertNull(DrinkEntry(id = 1, volumeMl = "0", alcoholPercent = "35", priceClp = "6000").calculate())
        assertNull(DrinkEntry(id = 1, volumeMl = "700", alcoholPercent = "35", priceClp = "0").calculate())
    }
}
