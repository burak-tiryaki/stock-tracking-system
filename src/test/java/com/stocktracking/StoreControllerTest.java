package com.stocktracking;

import com.stocktracking.repository.*;
import java.io.*;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StoreControllerTest {
    private final ShopRepository repo = mock(ShopRepository.class);
    private final Snapshot row = new Snapshot();
    private final MockHttpSession session = new MockHttpSession();
    private MockMvc mvc;

    @BeforeEach void setup() throws Exception {
        Shop shop = new Shop("test-admin");
        shop.employee("admin", "desk", "test-desk", false, true, 10);
        shop.catalog("admin", "Paint", "Interior", "123", "KG", 3.5, false, 200, 20, 5, true, true);
        shop.move("admin", "R1", "Paint", 30, 100, "", "IN", "");
        var bytes = new ByteArrayOutputStream();
        try (var out = new ObjectOutputStream(bytes)) { out.writeObject(shop); }
        row.id = 1L;
        row.version = 1L;
        row.payload = bytes.toByteArray();
        when(repo.findById(1L)).thenReturn(Optional.of(row));
        when(repo.saveAndFlush(row)).thenAnswer(call -> {
            row.version++;
            return row;
        });
        mvc = MockMvcBuilders.standaloneSetup(new StoreController(repo)).build();
    }

    private ResultActions login(String name, String password) throws Exception {
        return mvc.perform(post("/desk").session(session).param("action", "login")
                .param("username", name).param("password", password)).andExpect(status().isOk());
    }

    private ResultActions send(String action, String... args) throws Exception {
        var request = post("/desk").session(session).param("action", action)
                .param("version", row.version.toString());
        for (int i = 0; i < args.length; i++) request.param("f" + i, args[i]);
        return mvc.perform(request).andExpect(status().isOk());
    }

    @Test void anonymousAndInvalidLoginCannotReadStore() throws Exception {
        mvc.perform(get("/")).andExpect(view().name("store"));
        send("view").andExpect(content().string("{}"));
        login("admin", "wrong").andExpect(jsonPath("$.error").exists());
        send("view").andExpect(jsonPath("$.products").doesNotExist());
        verify(repo, never()).saveAndFlush(any());
    }

    @Test void cashierCannotSeeFinancialDataOrChangeStock() throws Exception {
        login("desk", "test-desk").andExpect(jsonPath("$.manager").value(false))
                .andExpect(jsonPath("$.employees").doesNotExist())
                .andExpect(jsonPath("$.moves").doesNotExist());
        send("move", "R2", "Paint", "2", "100", "", "IN", "")
                .andExpect(jsonPath("$.error").exists());
        verify(repo, never()).saveAndFlush(any());
        send("logout").andExpect(content().string("{}"));
        Assertions.assertTrue(session.isInvalid());
    }

    @Test void checkoutAndReversalsPersistAcrossRequests() throws Exception {
        login("admin", "test-admin").andExpect(jsonPath("$.manager").value(true));
        send("supplier", "Factory", "555").andExpect(jsonPath("$.suppliers[0][0]").value("Factory"));
        send("add", "Paint", "2.5", "KG", "10", "0", "Ada")
                .andExpect(jsonPath("$.cart[0][3]").value(540.0));
        send("view").andExpect(jsonPath("$.customer").value("Ada"));
        send("complete", "S1", "CARD", "true").andExpect(jsonPath("$.cart").isEmpty())
                .andExpect(jsonPath("$.receipts[0][0]").value("S1"))
                .andExpect(jsonPath("$.products[0][11]").value(27.5));
        send("refund", "B1", "S1", "0", "1", "KG", "colour")
                .andExpect(jsonPath("$.receipts[0][3]").value(1.5));
        send("cancel", "S1", "mistake", "true", "true")
                .andExpect(jsonPath("$.receipts").isEmpty());
        send("view").andExpect(jsonPath("$.products[0][11]").value(30.0));
    }

    @Test void removingLastLineClearsCartAndCustomer() throws Exception {
        login("desk", "test-desk");
        send("add", "Paint", "1", "KG", "0", "0", "Ada").andExpect(jsonPath("$.cart").isNotEmpty());
        send("remove", "0").andExpect(jsonPath("$.cart").isEmpty());
        send("view").andExpect(jsonPath("$.customer").value(""));
    }

    @Test void staleOrMalformedRequestsDoNotWrite() throws Exception {
        login("admin", "test-admin");
        mvc.perform(post("/desk").session(session).param("action","supplier")
                .param("version","0").param("f0","Old").param("f1","123"))
                .andExpect(jsonPath("$.error").value("Data changed. Refresh the page before retrying."));
        send("supplier", "bad|field", "555").andExpect(jsonPath("$.error").exists());
        send("unknown").andExpect(jsonPath("$.error").exists());
        verify(repo, never()).saveAndFlush(any());
    }
}
