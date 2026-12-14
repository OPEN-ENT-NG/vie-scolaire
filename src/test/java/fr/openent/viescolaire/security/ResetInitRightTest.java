package fr.openent.viescolaire.security;

import fr.wseduc.webutils.http.Binding;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.http.impl.headers.HeadersAdaptor;
import io.vertx.ext.unit.Async;
import io.vertx.ext.unit.TestContext;
import io.vertx.ext.unit.junit.VertxUnitRunner;
import org.entcore.common.user.UserInfos;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(VertxUnitRunner.class)
public class ResetInitRightTest {
    private static final String STRUCTURE_ID = "structure-1d";

    private ResetInitRight access;
    private HttpServerRequest request;
    private Binding binding;
    private MultiMap params;
    private UserInfos user;

    @Before
    public void setUp() {
        params = Mockito.spy(new HeadersAdaptor(new DefaultHttpHeaders()));
        binding = Mockito.mock(Binding.class);
        request = Mockito.mock(HttpServerRequest.class);
        Mockito.doReturn(params).when(request).params();
        user = new UserInfos();
        user.setAuthorizedActions(new ArrayList<>());
        user.setFunctions(new HashMap<>());
        access = new ResetInitRight();
    }

    @Test
    public void testDirector1DMemberIsAuthorized(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setAuthorizedActions(actions("viescolaire.presences.init.reset", "presences.init.settings.1d", "presences.init.popup"));

        assertAuthorization(ctx, true);
    }

    @Test
    public void testAdmlMemberWithStructureInScopeIsAuthorized(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setFunctions(function("ADMIN_LOCAL", STRUCTURE_ID));
        user.setAuthorizedActions(actions("viescolaire.presences.init.reset"));

        assertAuthorization(ctx, true);
    }

    @Test
    public void testSuperAdminMemberIsAuthorized(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setFunctions(function("SUPER_ADMIN"));
        user.setAuthorizedActions(actions("viescolaire.presences.init.reset"));

        assertAuthorization(ctx, true);
    }

    @Test
    public void testAdmlMemberWith1DRoleIsAuthorized(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setFunctions(function("ADMIN_LOCAL", STRUCTURE_ID));
        user.setAuthorizedActions(actions("viescolaire.presences.init.reset", "presences.init.settings.1d", "presences.init.popup"));

        assertAuthorization(ctx, true);
    }

    @Test
    public void testMixed1D2DUserMemberIsAuthorized(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setFunctions(function("ADMIN_LOCAL", STRUCTURE_ID));
        user.setAuthorizedActions(actions("viescolaire.presences.init.reset", "presences.init.settings.1d", "presences.init.settings.2d",
                "presences.init.popup"));

        assertAuthorization(ctx, true);
    }

    @Test
    public void testDirector1DNotMemberIsRefused(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList("other-structure"));
        user.setAuthorizedActions(actions("presences.init.settings.1d", "presences.init.popup"));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testMemberWithoutRightIsRefused(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setAuthorizedActions(actions("Viescolaire.view"));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testMemberWithSettings1DButWithoutPopupIsRefused(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setAuthorizedActions(actions("presences.init.settings.1d"));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testAdmlMemberWithStructureOutOfScopeIsRefused(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setFunctions(function("ADMIN_LOCAL", "other-structure"));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testMissingStructureIdIsRefused(TestContext ctx) {
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setAuthorizedActions(actions("presences.init.settings.1d", "presences.init.popup"));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testDirector1DWithoutFunctionsIsAuthorized(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setFunctions(null);
        user.setAuthorizedActions(actions("viescolaire.presences.init.reset", "presences.init.settings.1d", "presences.init.popup"));

        assertAuthorization(ctx, true);
    }

    @Test
    public void testDirector1DWithoutResetRightIsRefused(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setAuthorizedActions(actions("presences.init.settings.1d", "presences.init.popup"));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testAdmlWithoutResetRightIsRefused(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setFunctions(function("ADMIN_LOCAL", STRUCTURE_ID));
        user.setAuthorizedActions(actions("presences.init.settings.1d", "presences.init.popup"));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testSuperAdminWithoutResetRightIsRefused(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setFunctions(function("SUPER_ADMIN"));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testResetRightAloneIsRefused(TestContext ctx) {
        params.set("structureId", STRUCTURE_ID);
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setAuthorizedActions(actions("viescolaire.presences.init.reset"));

        assertAuthorization(ctx, false);
    }

    private void assertAuthorization(TestContext ctx, boolean expected) {
        Async async = ctx.async();
        access.authorize(request, binding, user, result -> {
            ctx.assertEquals(expected, result);
            async.complete();
        });
        async.awaitSuccess(10000);
    }

    private static List<UserInfos.Action> actions(String... displayNames) {
        List<UserInfos.Action> actions = new ArrayList<>();
        for (String displayName : displayNames) {
            UserInfos.Action action = new UserInfos.Action();
            action.setDisplayName(displayName);
            actions.add(action);
        }
        return actions;
    }

    private static Map<String, UserInfos.Function> function(String code, String... scope) {
        UserInfos.Function function = new UserInfos.Function();
        function.setCode(code);
        function.setScope(Arrays.asList(scope));
        Map<String, UserInfos.Function> functions = new HashMap<>();
        functions.put(code, function);
        return functions;
    }
}
