package com.cfc.system.hr;

import com.cfc.system.hr.entity.HrEmployee;
import com.cfc.system.hr.entity.HrEmployeeEmployment;
import jakarta.persistence.JoinColumn;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class HrDomainIsolationTest {

    @Test
    void employeeDomainHasNoLegacyBookingEntityReferenceOrUserJoinColumn() {
        assertThat(Arrays.stream(HrEmployee.class.getDeclaredFields())
                .map(Field::getType)
                .map(Class::getPackageName))
                .doesNotContain("com.cfc.system.account.entity",
                        "com.cfc.system.booking.entity",
                        "com.cfc.system.notification.entity");

        assertThat(Arrays.stream(HrEmployee.class.getDeclaredFields())
                .map(field -> field.getAnnotation(JoinColumn.class))
                .filter(annotation -> annotation != null)
                .map(JoinColumn::name))
                .doesNotContain("user_id");
    }

    @Test
    void derivedExcelValuesAreNotPersistedAsEmployeeFields() {
        assertThat(Arrays.stream(HrEmployee.class.getDeclaredFields()).map(Field::getName))
                .doesNotContain("age", "yearsOfService", "totalIncome");
        assertThat(Arrays.stream(HrEmployeeEmployment.class.getDeclaredFields()).map(Field::getName))
                .doesNotContain("age", "yearsOfService", "totalIncome");
    }
}
