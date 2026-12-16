package fr.openent.viescolaire.security;

import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.ext.unit.Async;
import io.vertx.ext.unit.TestContext;
import io.vertx.ext.unit.junit.VertxUnitRunner;
import org.entcore.common.user.UserInfos;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

import static fr.openent.viescolaire.security.WorkflowActionUtils.PRESENCES_INIT_POPUP;
import static fr.openent.viescolaire.security.WorkflowActionUtils.PRESENCES_INIT_RESET;
import static fr.openent.viescolaire.security.WorkflowActionUtils.PRESENCES_INIT_SETTINGS_1D;

@RunWith(VertxUnitRunner.class)
public class ResetInitRightTest {
    private static final String STRUCTURE_ID = "structure-1d";

    private final HttpServerRequest request = Mockito.mock(HttpServerRequest.class);
    private final UserInfos user = new UserInfos();

    @Before
    public void setUp() {
        Mockito.doReturn(MultiMap.caseInsensitiveMultiMap().set("structureId", STRUCTURE_ID)).when(request).params();
        user.setStructures(Collections.singletonList(STRUCTURE_ID));
    }

    @Test
    public void testDirector1DMemberIsAuthorized(TestContext ctx) {
        grant(PRESENCES_INIT_RESET, PRESENCES_INIT_SETTINGS_1D, PRESENCES_INIT_POPUP);
        assertAuthorization(ctx, true);
    }

    @Test
    public void testAdmlWithStructureInScopeIsAuthorized(TestContext ctx) {
        user.setFunctions(functions("ADMIN_LOCAL", STRUCTURE_ID));
        grant(PRESENCES_INIT_RESET);
        assertAuthorization(ctx, true);
    }

    @Test
    public void testSuperAdminIsAuthorized(TestContext ctx) {
        user.setFunctions(functions("SUPER_ADMIN"));
        grant(PRESENCES_INIT_RESET);
        assertAuthorization(ctx, true);
    }

    @Test
    public void testNonMemberIsRefused(TestContext ctx) {
        user.setStructures(Collections.singletonList("other-structure"));
        grant(PRESENCES_INIT_RESET, PRESENCES_INIT_SETTINGS_1D, PRESENCES_INIT_POPUP);
        assertAuthorization(ctx, false);
    }

    @Test
    public void testDirector1DWithoutPopupRightIsRefused(TestContext ctx) {
        grant(PRESENCES_INIT_RESET, PRESENCES_INIT_SETTINGS_1D);
        assertAuthorization(ctx, false);
    }

    @Test
    public void testAdmlWithStructureOutOfScopeIsRefused(TestContext ctx) {
        user.setFunctions(functions("ADMIN_LOCAL", "other-structure"));
        grant(PRESENCES_INIT_RESET);
        assertAuthorization(ctx, false);
    }

    @Test
    public void testResetRightWithoutRoleIsRefused(TestContext ctx) {
        grant(PRESENCES_INIT_RESET);
        assertAuthorization(ctx, false);
    }

    @Test
    public void testEveryRoleWithoutResetRightIsRefused(TestContext ctx) {
        final Map<String, UserInfos.Function> functions = functions("ADMIN_LOCAL", STRUCTURE_ID);
        functions.putAll(functions("SUPER_ADMIN"));
        user.setFunctions(functions);
        grant(PRESENCES_INIT_SETTINGS_1D, PRESENCES_INIT_POPUP);
        assertAuthorization(ctx, false);
    }

    private void assertAuthorization(TestContext ctx, boolean expected) {
        final Async async = ctx.async();
        new ResetInitRight().authorize(request, null, user, result -> {
            ctx.assertEquals(expected, result);
            async.complete();
        });
    }

    private void grant(String... displayNames) {
        user.setAuthorizedActions(Arrays.stream(displayNames).map(displayName -> {
            final UserInfos.Action action = new UserInfos.Action();
            action.setDisplayName(displayName);
            return action;
        }).collect(Collectors.toList()));
    }

    private static Map<String, UserInfos.Function> functions(String code, String... scope) {
        final UserInfos.Function function = new UserInfos.Function();
        function.setCode(code);
        function.setScope(Arrays.asList(scope));
        final Map<String, UserInfos.Function> functions = new HashMap<>();
        functions.put(code, function);
        return functions;
    }
}
