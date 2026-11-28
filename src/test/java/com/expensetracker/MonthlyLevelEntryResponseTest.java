package com.expensetracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Month;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class MonthlyLevelEntryResponseTest {

    @Test
    void createsResponseFromHistoricalEntry() {
        YearMonth march = YearMonth.of(2027, Month.MARCH);

        MonthlyLevelEntryResponse response = MonthlyLevelEntryResponse.from(
                new MonthlyLevelEntry(march, UserLevel.EXPERT));


        assertEquals("2027-03", response.month());
        assertEquals("EXPERT", response.level().code());
        assertEquals("Эксперт", response.level().displayName());

    }

    @Test
    void serializesHistoricalEntryWithNestedLevel() throws Exception {
        var entry = new MonthlyLevelEntry(YearMonth.of(2027, Month.MARCH), UserLevel.EXPERT);
        var response = MonthlyLevelEntryResponse.from(entry);

        var mapper = new ObjectMapper();
        var json = mapper.readTree(mapper.writeValueAsString(response));

        assertEquals("2027-03", json.at("/month").asText());
        assertEquals("EXPERT", json.at("/level/code").asText());
        assertEquals("Эксперт", json.at("/level/displayName").asText());
    }
}
