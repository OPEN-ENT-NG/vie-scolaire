package fr.openent.viescolaire.service.impl;

import fr.openent.viescolaire.model.SubjectModel;
import fr.openent.viescolaire.service.*;
import io.vertx.core.*;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.eventbus.Message;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.unit.Async;
import io.vertx.ext.unit.TestContext;
import io.vertx.ext.unit.junit.VertxUnitRunner;
import org.entcore.common.sql.Sql;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static fr.openent.Viescolaire.EDT_ADDRESS;
import static fr.openent.Viescolaire.PRESENCES_ADDRESS;

@RunWith(VertxUnitRunner.class)
public class DefaultInitServiceResetInitializationTest {
    private static final String STRUCTURE_ID = "structure-1d";
    private static final String SUBJECT_ID = "subject-999999";
    private static final ZoneId ZONE = ZoneId.of("Europe/Paris");

    private final Sql sql = Mockito.mock(Sql.class);
    private final EventBus eb = Mockito.mock(EventBus.class);
    private final MatiereService matiereService = Mockito.mock(MatiereService.class);
    private final ServicesService servicesService = Mockito.mock(ServicesService.class);

    private final List<String> steps = new ArrayList<>();
    private final Map<String, JsonObject> busMessages = new HashMap<>();
    private final Map<String, JsonObject> busReplies = new HashMap<>();

    private ServiceFactory serviceFactory;

    @Before
    public void setUp() {
        serviceFactory = Mockito.mock(ServiceFactory.class);
        Mockito.doReturn(sql).when(serviceFactory).sql();
        Mockito.doReturn(eb).when(serviceFactory).getEventbus();
        Mockito.doReturn(new JsonObject()).when(serviceFactory).config();
        Mockito.doReturn(matiereService).when(serviceFactory).matiereService();
        Mockito.doReturn(servicesService).when(serviceFactory).servicesService();

        busReplies.put(EDT_ADDRESS, okReply());
        busReplies.put(PRESENCES_ADDRESS, okReply());
        stubBus();
        stubViescoFlag();

        Mockito.doReturn(Future.succeededFuture(new SubjectModel(new JsonObject().put("id", SUBJECT_ID))))
                .when(matiereService).getSubjectByCode(STRUCTURE_ID, "999999");
        Mockito.doAnswer(invocation -> {
            steps.add("delete-services");
            return Future.succeededFuture(new JsonObject());
        }).when(servicesService).deleteServiceBySubjectId(STRUCTURE_ID, SUBJECT_ID);
    }

    private InitService initServiceAt(LocalDate today) {
        Mockito.doReturn(Clock.fixed(today.atStartOfDay(ZONE).toInstant(), ZONE)).when(serviceFactory).clock();
        return new DefaultInitService(serviceFactory);
    }

    @Test
    public void testResetInitializationRunsEveryStepInOrder(TestContext ctx) {
        final Async async = ctx.async();

        initServiceAt(LocalDate.of(2026, 12, 14)).resetInitialization(STRUCTURE_ID).onComplete(ctx.asyncAssertSuccess(v -> {
            ctx.assertEquals(Arrays.asList("delete-courses-subject", "delete-services", "reset-init", "viesco-flag"), steps);
            final JsonObject edtMessage = busMessages.get(EDT_ADDRESS);
            ctx.assertEquals(STRUCTURE_ID, edtMessage.getString("structureId"));
            ctx.assertEquals(SUBJECT_ID, edtMessage.getString("subjectId"));
            ctx.assertEquals("2026-08-01T00:00:00", edtMessage.getString("startDate"));
            ctx.assertEquals(STRUCTURE_ID, busMessages.get(PRESENCES_ADDRESS).getString("structureId"));
            async.complete();
        }));
    }

    @Test
    public void testResetInitializationWithoutDefaultSubjectOnlyResetsFlags(TestContext ctx) {
        final Async async = ctx.async();
        Mockito.doReturn(Future.succeededFuture(null)).when(matiereService).getSubjectByCode(STRUCTURE_ID, "999999");

        initServiceAt(LocalDate.of(2026, 12, 14)).resetInitialization(STRUCTURE_ID).onComplete(ctx.asyncAssertSuccess(v -> {
            ctx.assertEquals(Arrays.asList("reset-init", "viesco-flag"), steps);
            async.complete();
        }));
    }

    @Test
    public void testResetInitializationStopsBeforeFlagsWhenCoursesDeletionFails(TestContext ctx) {
        final Async async = ctx.async();
        busReplies.put(EDT_ADDRESS, errorReply("mongo error"));

        initServiceAt(LocalDate.of(2026, 12, 14)).resetInitialization(STRUCTURE_ID).onComplete(ctx.asyncAssertFailure(err -> {
            ctx.assertEquals(Arrays.asList("delete-courses-subject"), steps);
            async.complete();
        }));
    }

    @Test
    public void testResetInitializationBeforeAugustFirstDeletesCoursesFromPreviousAugustFirst(TestContext ctx) {
        assertCoursesDeletedFrom(ctx, LocalDate.of(2026, 7, 31), "2025-08-01T00:00:00");
    }

    @Test
    public void testResetInitializationOnAugustFirstDeletesCoursesFromThatDay(TestContext ctx) {
        assertCoursesDeletedFrom(ctx, LocalDate.of(2026, 8, 1), "2026-08-01T00:00:00");
    }

    @Test
    public void testResetInitializationAfterAugustFirstDeletesCoursesFromCurrentAugustFirst(TestContext ctx) {
        assertCoursesDeletedFrom(ctx, LocalDate.of(2026, 8, 2), "2026-08-01T00:00:00");
    }

    private void assertCoursesDeletedFrom(TestContext ctx, LocalDate today, String expectedStartDate) {
        final Async async = ctx.async();
        initServiceAt(today).resetInitialization(STRUCTURE_ID).onComplete(ctx.asyncAssertSuccess(v -> {
            ctx.assertEquals(expectedStartDate, busMessages.get(EDT_ADDRESS).getString("startDate"));
            async.complete();
        }));
    }

    @SuppressWarnings("unchecked")
    private void stubBus() {
        Mockito.doAnswer(invocation -> {
            final String address = invocation.getArgument(0);
            final JsonObject action = invocation.getArgument(1);
            final Handler<AsyncResult<Message<JsonObject>>> handler = invocation.getArgument(2);
            steps.add(action.getString("action"));
            busMessages.put(address, action);
            final Message<JsonObject> reply = Mockito.mock(Message.class);
            Mockito.doReturn(busReplies.get(address)).when(reply).body();
            handler.handle(Future.succeededFuture(reply));
            return eb;
        }).when(eb).request(Mockito.anyString(), Mockito.any(JsonObject.class), Mockito.any(Handler.class));
    }

    @SuppressWarnings("unchecked")
    private void stubViescoFlag() {
        Mockito.doAnswer(invocation -> {
            final JsonArray params = invocation.getArgument(1);
            final Handler<Message<JsonObject>> handler = invocation.getArgument(2);
            if (STRUCTURE_ID.equals(params.getString(0)) && Boolean.FALSE.equals(params.getBoolean(1))) {
                steps.add("viesco-flag");
            }
            final Message<JsonObject> reply = Mockito.mock(Message.class);
            Mockito.doReturn(new JsonObject().put("status", "ok").put("results", new JsonArray())
                    .put("fields", new JsonArray())).when(reply).body();
            handler.handle(reply);
            return sql;
        }).when(sql).prepared(Mockito.anyString(), Mockito.any(JsonArray.class), Mockito.any(Handler.class));
    }

    private static JsonObject okReply() {
        return new JsonObject().put("status", "ok").put("result", new JsonObject());
    }

    private static JsonObject errorReply(String message) {
        return new JsonObject().put("status", "error").put("message", message);
    }
}
