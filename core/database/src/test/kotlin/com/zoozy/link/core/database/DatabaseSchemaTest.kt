package com.zoozy.link.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DatabaseSchemaTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), ZoozyDatabase::class.java)

    @Test
    fun exportedSchemaMatchesTheCurrentVersion() {
        // Creating the database from the exported JSON proves the schema file is present and valid.
        helper.createDatabase("schema-check", ZoozyDatabase.VERSION).close()
        // Every version after the first must ship a migration so player data is never wiped.
        assertThat(ZoozyDatabase.MIGRATIONS.size).isEqualTo(ZoozyDatabase.VERSION - 1)
        helper.runMigrationsAndValidate("schema-check", ZoozyDatabase.VERSION, true, *ZoozyDatabase.MIGRATIONS).close()
    }
}
