package fr.openent.viescolaire.service.impl;

import fr.openent.viescolaire.model.Period;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static fr.openent.Viescolaire.EDT_ADDRESS;
import static fr.openent.Viescolaire.PRESENCES_ADDRESS;

@RunWith(VertxUnitRunner.class)
public class DefaultInitServiceResetInitializationTest {
    private static final String STRUCTURE_ID = "structure-1d";
    private static final String SUBJECT_ID = "subject-999999";
    private static final String SCHOOL_YEAR_START = "2026-09-01T00:00:00.000";

    private final Sql sql = Mockito.mock(Sql.class);
    private final EventBus eb = Mockito.mock(EventBus.class);
    private final MatiereService matiereService = Mockito.mock(MatiereService.class);
    private final ServicesService servicesService = Mockito.mock(ServicesService.class);
    private final PeriodeAnneeService periodeAnneeService = Mockito.mock(PeriodeAnneeService.class);

    private final List<String> steps = new ArrayList<>();
    private final Map<String, JsonObject> busMessages = new HashMap<>();
    private final Map<String, JsonObject> busReplies = new HashMap<>();

    private InitService initService;

    @Before
    public void setUp() {
        ServiceFactory serviceFactory = Mockito.mock(ServiceFactory.class);
        Mockito.doReturn(sql).when(serviceFactory).sql();
        Mockito.doReturn(eb).when(serviceFactory).getEventbus();
        Mockito.doReturn(new JsonObject()).when(serviceFactory).config();
        Mockito.doReturn(matiereService).when(serviceFactory).matiereService();
        Mockito.doReturn(servicesService).when(serviceFactory).servicesService();
        Mockito.doReturn(periodeAnneeService).when(serviceFactory).periodeAnneeService();

        busReplies.put(EDT_ADDRESS, okReply());
        busReplies.put(PRESENCES_ADDRESS, okReply());
        stubBus();
        stubViescoFlag();

        Mockito.doReturn(Future.succeededFuture(new SubjectModel(new JsonObject().put("id", SUBJECT_ID))))
                .when(matiereService).getSubjectByCode(STRUCTURE_ID, "999999");
        Mockito.doReturn(Future.succeededFuture(new Period(new JsonObject().put("start_date", SCHOOL_YEAR_START))))
                .when(periodeAnneeService).getPeriodeAnnee(STRUCTURE_ID);
        Mockito.doAnswer(invocation -> {
            steps.add("delete-services");
            return Future.succeededFuture(new JsonObject());
        }).when(servicesService).deleteServiceBySubjectId(STRUCTURE_ID, SUBJECT_ID);

        initService = new DefaultInitService(serviceFactory);
    }

    @Test
    public void testResetInitializationRunsEveryStepInOrder(TestContext ctx) {
        Async async = ctx.async();

        initService.resetInitialization(STRUCTURE_ID).onComplete(ctx.asyncAssertSuccess(v -> {
            ctx.assertEquals(listOf("delete-courses-subject", "delete-services", "reset-init", "viesco-flag"), steps);
            JsonObject edtMessage = busMessages.get(EDT_ADDRESS);
            ctx.assertEquals(STRUCTURE_ID, edtMessage.getString("structureId"));
            ctx.assertEquals(SUBJECT_ID, edtMessage.getString("subjectId"));
            ctx.assertEquals(SCHOOL_YEAR_START, edtMessage.getString("startDate"));
            ctx.assertEquals(STRUCTURE_ID, busMessages.get(PRESENCES_ADDRESS).getString("structureId"));
            async.complete();
        }));
    }

    @Test
    public void testResetInitializationWithoutDefaultSubjectOnlyResetsFlags(TestContext ctx) {
        Async async = ctx.async();
        Mockito.doReturn(Future.succeededFuture(null)).when(matiereService).getSubjectByCode(STRUCTURE_ID, "999999");

        initService.resetInitialization(STRUCTURE_ID).onComplete(ctx.asyncAssertSuccess(v -> {
            ctx.assertEquals(listOf("reset-init", "viesco-flag"), steps);
            async.complete();
        }));
    }

    @Test
    public void testResetInitializationStopsBeforeFlagsWhenCoursesDeletionFails(TestContext ctx) {
        Async async = ctx.async();
        busReplies.put(EDT_ADDRESS, errorReply("mongo error"));

        initService.resetInitialization(STRUCTURE_ID).onComplete(ctx.asyncAssertFailure(err -> {
            ctx.assertEquals(listOf("delete-courses-subject"), steps);
            async.complete();
        }));
    }

    @Test
    public void testResetInitializationWithoutSchoolYearDeletesCoursesWithoutStartDate(TestContext ctx) {
        Async async = ctx.async();
        Mockito.doReturn(Future.succeededFuture(new Period(new JsonObject())))
                .when(periodeAnneeService).getPeriodeAnnee(STRUCTURE_ID);

        initService.resetInitialization(STRUCTURE_ID).onComplete(ctx.asyncAssertSuccess(v -> {
            ctx.assertEquals(listOf("delete-courses-subject", "delete-services", "reset-init", "viesco-flag"), steps);
            ctx.assertFalse(busMessages.get(EDT_ADDRESS).containsKey("startDate"));
            async.complete();
        }));
    }

    @SuppressWarnings("unchecked")
    private void stubBus() {
        Mockito.doAnswer(invocation -> {
            String address = invocation.getArgument(0);
            JsonObject action = invocation.getArgument(1);
            Handler<AsyncResult<Message<JsonObject>>> handler = invocation.getArgument(2);
            steps.add(action.getString("action"));
            busMessages.put(address, action);
            Message<JsonObject> reply = Mockito.mock(Message.class);
            Mockito.doReturn(busReplies.get(address)).when(reply).body();
            handler.handle(Future.succeededFuture(reply));
            return eb;
        }).when(eb).request(Mockito.anyString(), Mockito.any(JsonObject.class), Mockito.any(Handler.class));
    }

    @SuppressWarnings("unchecked")
    private void stubViescoFlag() {
        Mockito.doAnswer(invocation -> {
            JsonArray params = invocation.getArgument(1);
            Handler<Message<JsonObject>> handler = invocation.getArgument(2);
            if (STRUCTURE_ID.equals(params.getString(0)) && Boolean.FALSE.equals(params.getBoolean(1))) {
                steps.add("viesco-flag");
            }
            Message<JsonObject> reply = Mockito.mock(Message.class);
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

    private static List<String> listOf(String... values) {
        List<String> list = new ArrayList<>();
        for (String value : values) list.add(value);
        return list;
    }
}
