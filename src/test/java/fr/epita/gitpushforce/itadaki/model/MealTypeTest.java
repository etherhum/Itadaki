package fr.epita.gitpushforce.itadaki.model;

import java.time.LocalTime;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import fr.epita.gitpushforce.itadaki.model.enums.MealType;

import static org.assertj.core.api.Assertions.assertThat;

class MealTypeTest {

    @ParameterizedTest
    @CsvSource({ "04:59,DINNER", "05:00,BREAKFAST", "10:59,BREAKFAST", "11:00,LUNCH", "14:59,LUNCH", "15:00,SNACK",
            "17:59,SNACK", "18:00,DINNER", "23:30,DINNER", "00:15,DINNER" })
    void mealTypeIsDeducedFromTheHour(String time, MealType expected) {
        assertThat(MealType.fromTime(LocalTime.parse(time))).isEqualTo(expected);
    }
}
