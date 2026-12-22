package com.sreeyasewu.assetlending;

@org.springframework.test.context.ActiveProfiles("mysql")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "PHASE0_MYSQL_TEST", matches = "true")
@org.springframework.test.context.TestPropertySource(properties = "spring.datasource.url=${PHASE0_TEST_DB_URL}")
class MySqlCrossFeatureAcceptanceTests extends CrossFeatureAcceptanceTests {}
