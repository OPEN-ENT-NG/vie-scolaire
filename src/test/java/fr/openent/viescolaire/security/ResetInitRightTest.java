package fr.openent.viescolaire.security;

import io.vertx.core.Future;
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

import static fr.openent.viescolaire.security.WorkflowActionUtils.PRESENCES_INIT_RESET;
import static fr.openent.viescolaire.security.WorkflowActionUtils.PRESENCES_INIT_SETTINGS_1D;

@RunWith(VertxUnitRunner.class)
public class ResetInitRightTest {
    private static final String STRUCTURE_ID = "structure-1d";

    private final HttpServerRequest request = Mockito.mock(HttpServerRequest.class);
    private final UserInfos user = new UserInfos();
    private boolean rightsInStructure;

    @Before
    public void setUp() {
        Mockito.doReturn(MultiMap.caseInsensitiveMultiMap().set("structureId", STRUCTURE_ID)).when(request).params();
        user.setStructures(Collections.singletonList(STRUCTURE_ID));
        user.setFunctions(functions("ADMIN_LOCAL", STRUCTURE_ID));
        grant(PRESENCES_INIT_RESET, PRESENCES_INIT_SETTINGS_1D);
        rightsInStructure = true;
    }

    @Test
    public void testAdmlWithRightsInStructureIsAuthorized(TestContext ctx) {
        assertAuthorization(ctx, true);
    }

    @Test
    public void testRightsOnlyInAnotherStructureAreRefused(TestContext ctx) {
        rightsInStructure = false;
        assertAuthorization(ctx, false);
    }

    @Test
    public void testSuperAdminWithoutAdmlIsRefused(TestContext ctx) {
        user.setFunctions(functions("SUPER_ADMIN"));
        assertAuthorization(ctx, false);
    }

    @Test
    public void testDirector1DWithoutAdmlIsRefused(TestContext ctx) {
        user.setFunctions(new HashMap<>());
        assertAuthorization(ctx, false);
    }

    @Test
    public void testAdmlWithStructureOutOfScopeIsRefused(TestContext ctx) {
        user.setFunctions(functions("ADMIN_LOCAL", "other-structure"));
        assertAuthorization(ctx, false);
    }

    @Test
    public void testAdmlWithoutSettings1DIsRefused(TestContext ctx) {
        grant(PRESENCES_INIT_RESET);
        assertAuthorization(ctx, false);
    }

    @Test
    public void testNonMemberIsRefused(TestContext ctx) {
        user.setStructures(Collections.singletonList("other-structure"));
        assertAuthorization(ctx, false);
    }

    @Test
    public void testWithoutResetRightIsRefused(TestContext ctx) {
        grant(PRESENCES_INIT_SETTINGS_1D);
        assertAuthorization(ctx, false);
    }

    private void assertAuthorization(TestContext ctx, boolean expected) {
        final Async async = ctx.async();
        new ResetInitRight() {
            @Override
            protected Future<Boolean> hasResetRightsInStructure(String userId, String structureId) {
                return Future.succeededFuture(rightsInStructure);
            }
        }.authorize(request, null, user, result -> {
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
