package fr.openent.viescolaire.security;

import fr.wseduc.webutils.http.Binding;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.DefaultFunctions;
import org.entcore.common.user.UserInfos;

import java.util.Optional;

public class ResetInitRight implements ResourcesProvider {
    @Override
    public void authorize(HttpServerRequest resourceRequest, Binding binding, UserInfos user, Handler<Boolean> handler) {
        final String structureId = WorkflowActionUtils.getParamStructure(resourceRequest);
        handler.handle(structureId != null && user.getStructures().contains(structureId)
                && WorkflowActionUtils.hasRight(user, WorkflowActionUtils.PRESENCES_INIT_RESET)
                && (isSuperAdmin(user) || isAdmlOfStructure(user, structureId) || isDirector1D(user)));
    }

    private static boolean isSuperAdmin(UserInfos user) {
        return Optional.ofNullable(user.getFunctions())
                .map(functions -> functions.containsKey(DefaultFunctions.SUPER_ADMIN))
                .orElse(false);
    }

    private static boolean isAdmlOfStructure(UserInfos user, String structureId) {
        return Optional.ofNullable(user.getFunctions())
                .map(functions -> functions.get(DefaultFunctions.ADMIN_LOCAL))
                .map(UserInfos.Function::getScope)
                .map(scope -> scope.contains(structureId))
                .orElse(false);
    }

    private static boolean isDirector1D(UserInfos user) {
        return WorkflowActionUtils.hasRight(user, WorkflowActionUtils.PRESENCES_INIT_SETTINGS_1D)
                && WorkflowActionUtils.hasRight(user, WorkflowActionUtils.PRESENCES_INIT_POPUP);
    }
}
