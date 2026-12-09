package pk.qist.device.auth

import java.io.IOException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class SigninChoicesTest {
    @Test
    fun legacyRequestHasNoChoices() {
        assertEquals(emptyList<String>(), parseSigninChoices(null))
    }

    @Test
    fun choicesPreserveLeadingZerosAndOrder() {
        assertEquals(listOf("074", "123", "900"), parseSigninChoices(Json.parseToJsonElement("""["074","123","900"]""")))
    }

    @Test(expected = IOException::class)
    fun repeatedChoicesAreRejected() {
        parseSigninChoices(Json.parseToJsonElement("""["074","074","900"]"""))
    }

    @Test(expected = IOException::class)
    fun nonStringChoicesAreRejected() {
        parseSigninChoices(Json.parseToJsonElement("""[74,"123","900"]"""))
    }
}
