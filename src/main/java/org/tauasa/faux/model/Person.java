package org.tauasa.faux.model;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;

/**
 * A fictitious person.
 *
 * <p>Age is not stored, because a stored age goes stale. Call
 * {@link #ageOn(LocalDate)} with the date you want it for.
 *
 * @param name        first name and surname
 * @param gender      gender
 * @param region      region the names were drawn from
 * @param dateOfBirth date of birth
 * @param email       email address; a generated one is at the employer's domain
 * @param phone       phone number; a generated one is in the fictional 555-0100 to 555-0199 range
 * @param address     postal address
 * @param employer    employer
 * @param jobTitle    job title at the employer, such as {@code "Software Engineer"}; may be empty
 */
public record Person(
        Name name,
        Gender gender,
        Region region,
        LocalDate dateOfBirth,
        String email,
        String phone,
        Address address,
        Company employer,
        String jobTitle) {

    /**
     * Rejects {@code null} fields.
     *
     * @param name        first name and surname
     * @param gender      gender
     * @param region      region the names were drawn from
     * @param dateOfBirth date of birth
     * @param email       email address; a generated one is at the employer's domain
     * @param phone       phone number; a generated one is in the fictional 555-0100 to 555-0199 range
     * @param address     postal address
     * @param employer    employer
     * @param jobTitle    job title at the employer; may be empty
     * @throws NullPointerException if any field is {@code null}
     */
    public Person {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(gender, "gender");
        Objects.requireNonNull(region, "region");
        Objects.requireNonNull(dateOfBirth, "dateOfBirth");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(phone, "phone");
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(employer, "employer");
        Objects.requireNonNull(jobTitle, "jobTitle");
    }

    /**
     * A person with no job title: {@link #jobTitle()} is empty. Builds a
     * {@code Person} the way it was built before 0.9.0.
     *
     * @param name        first name and surname
     * @param gender      gender
     * @param region      region the names were drawn from
     * @param dateOfBirth date of birth
     * @param email       email address
     * @param phone       phone number
     * @param address     postal address
     * @param employer    employer
     * @throws NullPointerException if any field is {@code null}
     */
    public Person(Name name, Gender gender, Region region, LocalDate dateOfBirth, String email, String phone,
                  Address address, Company employer) {
        this(name, gender, region, dateOfBirth, email, phone, address, employer, "");
    }

    /**
     * The first name, the same as {@code name().firstName()}.
     *
     * @return given name
     */
    public String firstName() {
        return name.firstName();
    }

    /**
     * The surname, the same as {@code name().lastName()}.
     *
     * @return family name
     */
    public String lastName() {
        return name.lastName();
    }

    /**
     * Whole years old on the given date.
     *
     * @param date the date to measure age on
     * @return completed years between {@link #dateOfBirth()} and {@code date}
     * @throws IllegalArgumentException if {@code date} is before the date of birth
     */
    public int ageOn(LocalDate date) {
        Objects.requireNonNull(date, "date");
        if (date.isBefore(dateOfBirth)) {
            throw new IllegalArgumentException("date " + date + " is before date of birth " + dateOfBirth);
        }
        return Period.between(dateOfBirth, date).getYears();
    }
}
