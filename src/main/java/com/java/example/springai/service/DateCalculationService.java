package com.java.example.springai.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;

import org.springframework.stereotype.Service;

@Service
public class DateCalculationService {

    private final Set<LocalDate> publicHolidays;

    public DateCalculationService() {
        this(Set.of(LocalDate.parse("2026-01-01"))); // demo holiday fixture
    }

    public DateCalculationService(Set<LocalDate> publicHolidays) {
        this.publicHolidays = Set.copyOf(publicHolidays);
    }

    public String countWorkingDays(String startDate, String endDate) {
        LocalDate start;
        LocalDate end;
        try {
            start = LocalDate.parse(startDate);
            end = LocalDate.parse(endDate);
        } catch (DateTimeParseException e) {
            return "Invalid date: start and end must be valid yyyy-MM-dd dates.";
        }

        if (end.isBefore(start)) {
            return "Invalid date range: end date is before start date.";
        }

        long workingDays = start.datesUntil(end.plusDays(1))
                .filter(date -> date.getDayOfWeek() != DayOfWeek.SATURDAY)
                .filter(date -> date.getDayOfWeek() != DayOfWeek.SUNDAY)
                .filter(date -> !publicHolidays.contains(date))
                .count();

        return "There are " + workingDays
                + " working days between " + startDate
                + " and " + endDate + ".";
    }
}
