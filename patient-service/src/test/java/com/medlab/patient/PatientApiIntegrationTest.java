package com.medlab.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class PatientApiIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void createThenGet() throws Exception {
        MvcResult created = mvc.perform(post("/api/v1/patients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ann Lee\",\"birthDate\":\"1990-05-17\",\"clinicId\":\"CL-042\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andReturn();

        String location = created.getResponse().getHeader("Location");
        assertThat(location).startsWith("/api/v1/patients/");

        mvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ann Lee"))
                .andExpect(jsonPath("$.birthDate").value("1990-05-17"))
                .andExpect(jsonPath("$.clinicId").value("CL-042"));
    }

    @Test
    void unknownPatientIs404() throws Exception {
        mvc.perform(get("/api/v1/patients/9b1d7a42-0c3e-4f58-8a6b-7e2d1c5f4a30"))
                .andExpect(status().isNotFound());
    }

    @Test
    void nonUuidIdIs400() throws Exception {
        mvc.perform(get("/api/v1/patients/not-a-uuid")).andExpect(status().isBadRequest());
    }
}
