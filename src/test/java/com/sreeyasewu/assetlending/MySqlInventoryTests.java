package com.sreeyasewu.assetlending;

/** Runs the same HTTP/transaction contract against the authoritative database engine. */
@org.springframework.test.context.ActiveProfiles("mysql")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "PHASE0_MYSQL_TEST", matches = "true")
@org.springframework.test.context.TestPropertySource(properties = "spring.datasource.url=${PHASE0_TEST_DB_URL}")
class MySqlInventoryTests extends InventoryTests {}
