package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.models.CustomUser
import com.dynatech2012.kamleonuserapp.models.KamleonLegal
import com.dynatech2012.kamleonuserapp.models.UserStatus
import com.dynatech2012.kamleonuserapp.models.cleanName
import com.dynatech2012.kamleonuserapp.models.newUserDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class NewUserDocumentTest {
    private val profile = CustomUser(
        "uid", "test@example.com", "Ada", "Test", UserStatus.active, dateOfBirth = Date(0),
        legal = KamleonLegal(healthConsent = true, privacyPolicyApp = true)
    )
    private val document = newUserDocument(profile, createdAt = "server time", languageId = "cat")

    @Test
    fun `has every field the web expects and none it forbids`() {
        assertEquals(
            setOf(
                "userID", "email", "name", "lastName", "dateOfBirth", "createdAt", "userStatus", "legal",
                "kamleonPermissions", "organizationsPermissions", "centersPermissions", "teamsPermissions",
                "userTypes", "address", "country", "city", "phone", "imageUrl", "rfid", "pin", "gender",
                "height", "weight", "token", "notifications", "settings", "onboarding", "languageID"
            ),
            document.keys
        )
    }

    @Test
    fun `starts as a free user`() {
        assertEquals("server time", document["createdAt"])
        assertEquals("active", document["userStatus"])
        assertEquals("none", document["gender"])
        assertEquals(listOf(""), document["userTypes"])
        assertEquals("", document["pin"])
        assertEquals("cat", document["languageID"])
        assertEquals(mapOf("firstLogin" to true), document["settings"])
        assertEquals(
            mapOf("healthConsent" to true, "privacyPolicyApp" to true, "privacyPolicyWeb" to false, "privacyPolicyAdmin" to false),
            document["legal"]
        )
        val permissions = document["kamleonPermissions"] as Map<*, *>
        assertEquals(false, permissions["roster"])
        assertEquals(emptyList<String>(), permissions["permissions"])
        assertEquals("", permissions["status"])
        assertNull(document["height"])
    }

    @Test
    fun `names keep letters, numbers, spaces, apostrophes and hyphens`() {
        assertEquals("Núria O'Neil-Puig 2", cleanName("  Núria O’Neil-Puig 2 "))
        assertEquals("Ada", cleanName("Ada!?<>_."))
        assertEquals("", cleanName("@@ ..."))
        assertEquals(64, cleanName("a".repeat(80)).length)
    }
}
