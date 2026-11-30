package com.thekkekkara.insiders.identity.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.lang.reflect.Proxy;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.thekkekkara.insiders.identity.controller.v1.BandController;
import com.thekkekkara.insiders.identity.controller.v1.RoleController;
import com.thekkekkara.insiders.identity.controller.v1.UserController;
import com.thekkekkara.insiders.identity.repository.mapper.BandRowMapper;
import com.thekkekkara.insiders.identity.repository.mapper.RoleRowMapper;
import com.thekkekkara.insiders.identity.repository.mapper.UserRowMapper;
import com.thekkekkara.insiders.identity.service.BandService;
import com.thekkekkara.insiders.identity.service.RoleService;
import com.thekkekkara.insiders.identity.service.UserService;

class ControllerErrorContractTests {
    private <T> T failingService(Class<T> type, RuntimeException failure) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> { throw failure; }));
    }

    private MockMvc mvc(RuntimeException failure) {
        return MockMvcBuilders.standaloneSetup(
                new BandController(failingService(BandService.class, failure), new BandRowMapper()),
                new UserController(failingService(UserService.class, failure), new UserRowMapper()),
                new RoleController(failingService(RoleService.class, failure), new RoleRowMapper()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void missingRecordsHaveConsistentJsonContract() throws Exception {
        MockMvc mvc = mvc(new ResourceNotFoundException("internal detail"));
        for (String path : new String[] {"/api/v1/bands/bandId?bandIdLong=1",
                "/api/v1/users/userId?userId=1", "/api/v1/bands/1/roles/1"}) {
            mvc.perform(get(path)).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value("Resource not found."));
        }
    }

    @Test
    void invalidIdentifiersAreRejectedBeforeServiceInvocation() throws Exception {
        MockMvc mvc = mvc(new IllegalStateException("service should not be called"));
        for (String path : new String[] {"/api/v1/bands/bandId?bandIdLong=0",
                "/api/v1/users/userId?userId=0", "/api/v1/bands/1/roles/0"}) {
            mvc.perform(get(path)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
    }

    @Test
    void internalFailureHasGenericJsonContract() throws Exception {
        mvc(new IllegalStateException("internal detail"))
                .perform(get("/api/v1/bands/bandId?bandIdLong=1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected server error occurred."));
    }
}
