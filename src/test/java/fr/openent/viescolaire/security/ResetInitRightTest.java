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
import java.util.stream.Collectors;

@RunWith(VertxUnitRunner.class)
public class ResetInitRightTest {
    private static final String STRUCTURE_ID = "structure-1d";
    private static final String RESET_RIGHT = "viescolaire.presences.init.reset";
    private static final String SETTINGS_1D = "presences.init.settings.1d";
    private static final String POPUP = "presences.init.popup";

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
        params.set("structureId", STRUCTURE_ID);
        user = new UserInfos();
        user.setStructures(Arrays.asList(STRUCTURE_ID));
        user.setAuthorizedActions(new ArrayList<>());
        access = new ResetInitRight();
    }

    @Test
    public void testDirector1DMemberIsAuthorized(TestContext ctx) {
        user.setAuthorizedActions(actions(RESET_RIGHT, SETTINGS_1D, POPUP));

        assertAuthorization(ctx, true);
    }

    @Test
    public void testAdmlWithStructureInScopeIsAuthorized(TestContext ctx) {
        user.setFunctions(function("ADMIN_LOCAL", STRUCTURE_ID));
        user.setAuthorizedActions(actions(RESET_RIGHT));

        assertAuthorization(ctx, true);
    }

    @Test
    public void testSuperAdminIsAuthorized(TestContext ctx) {
        user.setFunctions(function("SUPER_ADMIN"));
        user.setAuthorizedActions(actions(RESET_RIGHT));

        assertAuthorization(ctx, true);
    }

    @Test
    public void testNonMemberIsRefused(TestContext ctx) {
        user.setStructures(Arrays.asList("other-structure"));
        user.setAuthorizedActions(actions(RESET_RIGHT, SETTINGS_1D, POPUP));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testDirector1DWithoutPopupRightIsRefused(TestContext ctx) {
        user.setAuthorizedActions(actions(RESET_RIGHT, SETTINGS_1D));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testAdmlWithStructureOutOfScopeIsRefused(TestContext ctx) {
        user.setFunctions(function("ADMIN_LOCAL", "other-structure"));
        user.setAuthorizedActions(actions(RESET_RIGHT));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testResetRightWithoutRoleIsRefused(TestContext ctx) {
        user.setAuthorizedActions(actions(RESET_RIGHT));

        assertAuthorization(ctx, false);
    }

    @Test
    public void testEveryRoleWithoutResetRightIsRefused(TestContext ctx) {
        final Map<String, UserInfos.Function> functions = function("ADMIN_LOCAL", STRUCTURE_ID);
        functions.putAll(function("SUPER_ADMIN"));
        user.setFunctions(functions);
        user.setAuthorizedActions(actions(SETTINGS_1D, POPUP));

        assertAuthorization(ctx, false);
    }

    private void assertAuthorization(TestContext ctx, boolean expected) {
        final Async async = ctx.async();
        access.authorize(request, binding, user, result -> {
            ctx.assertEquals(expected, result);
            async.complete();
        });
        async.awaitSuccess(10000);
    }

    private static List<UserInfos.Action> actions(String... displayNames) {
        return Arrays.stream(displayNames)
                .map(displayName -> {
                    final UserInfos.Action action = new UserInfos.Action();
                    action.setDisplayName(displayName);
                    return action;
                })
                .collect(Collectors.toList());
    }

    private static Map<String, UserInfos.Function> function(String code, String... scope) {
        final UserInfos.Function function = new UserInfos.Function();
        function.setCode(code);
        function.setScope(Arrays.asList(scope));
        final Map<String, UserInfos.Function> functions = new HashMap<>();
        functions.put(code, function);
        return functions;
    }
}
