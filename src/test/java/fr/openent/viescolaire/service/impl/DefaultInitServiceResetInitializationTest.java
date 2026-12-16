package fr.openent.viescolaire.service.impl;

import fr.openent.viescolaire.model.SubjectModel;
import fr.openent.viescolaire.service.*;
import io.vertx.core.*;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.eventbus.Message;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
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
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);
    private static final ZoneId ZONE = ZoneId.of("Europe/Paris");
    private static final JsonObject OK_REPLY = new JsonObject().put("status", "ok").put("result", new JsonObject());

    private final Sql sql = Mockito.mock(Sql.class);
    private final EventBus eb = Mockito.mock(EventBus.class);
    private final MatiereService matiereService = Mockito.mock(MatiereService.class);
    private final ServicesService servicesService = Mockito.mock(ServicesService.class);
    private final ServiceFactory serviceFactory = Mockito.mock(ServiceFactory.class);

    private final List<String> steps = new ArrayList<>();
    private final Map<String, JsonObject> busMessages = new HashMap<>();
    private JsonObject edtReply = OK_REPLY;

    @Before
    public void setUp() {
        Mockito.doReturn(sql).when(serviceFactory).sql();
        Mockito.doReturn(eb).when(serviceFactory).getEventbus();
        Mockito.doReturn(new JsonObject()).when(serviceFactory).config();
        Mockito.doReturn(matiereService).when(serviceFactory).matiereService();
        Mockito.doReturn(servicesService).when(serviceFactory).servicesService();
        stubBus();
        stubSql();

        Mockito.doReturn(Future.succeededFuture(new SubjectModel(new JsonObject().put("id", SUBJECT_ID))))
                .when(matiereService).getSubjectByCode(STRUCTURE_ID, "999999");
        Mockito.doAnswer(invocation -> {
            steps.add("delete-services");
            return Future.succeededFuture(new JsonObject());
        }).when(servicesService).deleteServiceBySubjectId(STRUCTURE_ID, SUBJECT_ID);
    }

    @Test
    public void testResetInitializationRunsEveryStepInOrder(TestContext ctx) {
        resetAt(TODAY).onComplete(ctx.asyncAssertSuccess(v -> {
            ctx.assertEquals(Arrays.asList("delete-courses-subject", "delete-services", "reset-init", "viesco-flag"), steps);
            final JsonObject edtMessage = busMessages.get(EDT_ADDRESS);
            ctx.assertEquals(STRUCTURE_ID, edtMessage.getString("structureId"));
            ctx.assertEquals(SUBJECT_ID, edtMessage.getString("subjectId"));
            ctx.assertEquals("2026-08-01T00:00:00", edtMessage.getString("startDate"));
            ctx.assertEquals(STRUCTURE_ID, busMessages.get(PRESENCES_ADDRESS).getString("structureId"));
        }));
    }

    @Test
    public void testResetInitializationWithoutDefaultSubjectOnlyResetsFlags(TestContext ctx) {
        Mockito.doReturn(Future.succeededFuture(null)).when(matiereService).getSubjectByCode(STRUCTURE_ID, "999999");

        resetAt(TODAY).onComplete(ctx.asyncAssertSuccess(v ->
                ctx.assertEquals(Arrays.asList("reset-init", "viesco-flag"), steps)));
    }

    @Test
    public void testResetInitializationStopsBeforeFlagsWhenCoursesDeletionFails(TestContext ctx) {
        edtReply = new JsonObject().put("status", "error").put("message", "mongo error");

        resetAt(TODAY).onComplete(ctx.asyncAssertFailure(err ->
                ctx.assertEquals(Arrays.asList("delete-courses-subject"), steps)));
    }

    @Test
    public void testResetInitializationBeforeAugustFirstDeletesCoursesFromPreviousAugustFirst(TestContext ctx) {
        resetAt(LocalDate.of(2026, 7, 31)).onComplete(ctx.asyncAssertSuccess(v ->
                ctx.assertEquals("2025-08-01T00:00:00", busMessages.get(EDT_ADDRESS).getString("startDate"))));
    }

    @Test
    public void testResetInitializationOnAugustFirstDeletesCoursesFromThatDay(TestContext ctx) {
        resetAt(LocalDate.of(2026, 8, 1)).onComplete(ctx.asyncAssertSuccess(v ->
                ctx.assertEquals("2026-08-01T00:00:00", busMessages.get(EDT_ADDRESS).getString("startDate"))));
    }

    private Future<Void> resetAt(LocalDate today) {
        Mockito.doReturn(Clock.fixed(today.atStartOfDay(ZONE).toInstant(), ZONE)).when(serviceFactory).clock();
        return new DefaultInitService(serviceFactory).resetInitialization(STRUCTURE_ID);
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
            Mockito.doReturn(EDT_ADDRESS.equals(address) ? edtReply : OK_REPLY).when(reply).body();
            handler.handle(Future.succeededFuture(reply));
            return eb;
        }).when(eb).request(Mockito.anyString(), Mockito.any(JsonObject.class), Mockito.any(Handler.class));
    }

    @SuppressWarnings("unchecked")
    private void stubSql() {
        Mockito.doAnswer(invocation -> {
            final Handler<Message<JsonObject>> handler = invocation.getArgument(2);
            steps.add("viesco-flag");
            final Message<JsonObject> reply = Mockito.mock(Message.class);
            Mockito.doReturn(new JsonObject().put("status", "ok").put("results", new JsonArray())
                    .put("fields", new JsonArray())).when(reply).body();
            handler.handle(reply);
            return sql;
        }).when(sql).prepared(Mockito.anyString(), Mockito.any(JsonArray.class), Mockito.any(Handler.class));
    }
}
