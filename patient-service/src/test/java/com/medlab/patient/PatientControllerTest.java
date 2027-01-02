package com.medlab.patient;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medlab.common.model.Patient;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(PatientController.class)
class PatientControllerTest {

    private static final Patient SAVED = new Patient("p-1", "Ann Lee", LocalDate.of(1990, 5, 17), "CL-042");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    PatientService service;

    private ResultActions postJson(String json) throws Exception {
        return mvc.perform(post("/api/v1/patients").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String body(String fullName, String birthDate, String clinicId) {
        return "{" + field("fullName", fullName) + "," + field("birthDate", birthDate) + ","
                + field("clinicId", clinicId) + "}";
    }

    private static String field(String name, String value) {
        return "\"" + name + "\":" + (value == null ? "null" : "\"" + value + "\"");
    }

    @Test
    void createReturns201WithLocationAndBody() throws Exception {
        when(service.create(any())).thenReturn(SAVED);

        postJson(body("Ann Lee", "1990-05-17", "CL-042"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/patients/p-1"))
                .andExpect(jsonPath("$.id").value("p-1"))
                .andExpect(jsonPath("$.fullName").value("Ann Lee"))
                .andExpect(jsonPath("$.birthDate").value("1990-05-17"))
                .andExpect(jsonPath("$.clinicId").value("CL-042"));
    }

    @Test
    void getReturns200() throws Exception {
        String id = "3f2b8c1e-5d4a-4e7b-9a10-2c6d8e9f0a1b";
        when(service.get(id)).thenReturn(new Patient(id, "Ann Lee", LocalDate.of(1990, 5, 17), "CL-042"));

        mvc.perform(get("/api/v1/patients/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.fullName").value("Ann Lee"));
    }

    @Test
    void getReturns404WhenNotFound() throws Exception {
        String id = "9b1d7a42-0c3e-4f58-8a6b-7e2d1c5f4a30";
        when(service.get(id)).thenThrow(new PatientNotFoundException(id));

        mvc.perform(get("/api/v1/patients/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void getWithNonUuidIdReturns400() throws Exception {
        mvc.perform(get("/api/v1/patients/not-a-uuid")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void blankFullNameIs400() throws Exception {
        postJson(body("   ", "1990-05-17", "CL-042")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void missingFullNameIs400() throws Exception {
        postJson(body(null, "1990-05-17", "CL-042")).andExpect(status().isBadRequest());
    }

    @Test
    void fullNameOf200CharsIsAcceptedAnd201Is400() throws Exception {
        when(service.create(any())).thenReturn(SAVED);

        postJson(body("a".repeat(200), "1990-05-17", "CL-042")).andExpect(status().isCreated());
        postJson(body("a".repeat(201), "1990-05-17", "CL-042")).andExpect(status().isBadRequest());
    }

    @Test
    void missingBirthDateIs400() throws Exception {
        postJson(body("Ann Lee", null, "CL-042")).andExpect(status().isBadRequest());
    }

    @Test
    void futureBirthDateIs400() throws Exception {
        postJson(body("Ann Lee", LocalDate.now().plusDays(1).toString(), "CL-042"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void todayIsNotInThePast() throws Exception {
        postJson(body("Ann Lee", LocalDate.now().toString(), "CL-042")).andExpect(status().isBadRequest());
    }

    @Test
    void missingClinicIdIs400() throws Exception {
        postJson(body("Ann Lee", "1990-05-17", null)).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CL-1", "CL-12", "CL-0001", "XX-001", "cl-001", "CL001", "CL-00a", " CL-001", ""})
    void badClinicIdFormatIs400(String clinicId) throws Exception {
        postJson(body("Ann Lee", "1990-05-17", clinicId)).andExpect(status().isBadRequest());
    }

    /** Format only: the 001-300 range is clinic-service's knowledge, not a format rule. */
    @ParameterizedTest
    @ValueSource(strings = {"CL-000", "CL-001", "CL-300", "CL-999"})
    void anyThreeDigitClinicIdIsAccepted(String clinicId) throws Exception {
        when(service.create(any())).thenReturn(SAVED);

        postJson(body("Ann Lee", "1990-05-17", clinicId)).andExpect(status().isCreated());
    }

    @Test
    void unparsableDateIs400() throws Exception {
        postJson(body("Ann Lee", "not-a-date", "CL-042")).andExpect(status().isBadRequest());
    }

    @Test
    void malformedJsonIs400() throws Exception {
        postJson("{\"fullName\":").andExpect(status().isBadRequest());
    }

    @Test
    void clientSuppliedIdIsIgnored() throws Exception {
        when(service.create(any())).thenReturn(SAVED);

        postJson("{\"id\":\"hacker\",\"fullName\":\"Ann Lee\",\"birthDate\":\"1990-05-17\","
                + "\"clinicId\":\"CL-042\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("p-1"));
    }
}
