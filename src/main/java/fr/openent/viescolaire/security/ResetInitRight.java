package fr.openent.viescolaire.security;

import fr.wseduc.webutils.http.Binding;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.user.DefaultFunctions;
import org.entcore.common.user.UserInfos;

public class ResetInitRight implements ResourcesProvider {
    @Override
    public void authorize(HttpServerRequest resourceRequest, Binding binding, UserInfos user, Handler<Boolean> handler) {
        String structureId = WorkflowActionUtils.getParamStructure(resourceRequest);
        handler.handle(structureId != null && user.getStructures().contains(structureId)
                && WorkflowActionUtils.hasRight(user, WorkflowActionUtils.PRESENCES_INIT_RESET)
                && (isSuperAdmin(user) || isAdmlOfStructure(user, structureId) || isDirector1D(user)));
    }

    private static boolean isSuperAdmin(UserInfos user) {
        return user.getFunctions() != null && user.getFunctions().containsKey(DefaultFunctions.SUPER_ADMIN);
    }

    private static boolean isAdmlOfStructure(UserInfos user, String structureId) {
        if (user.getFunctions() == null) return false;
        UserInfos.Function adminLocal = user.getFunctions().get(DefaultFunctions.ADMIN_LOCAL);
        return adminLocal != null && adminLocal.getScope() != null && adminLocal.getScope().contains(structureId);
    }

    private static boolean isDirector1D(UserInfos user) {
        return WorkflowActionUtils.hasRight(user, WorkflowActionUtils.PRESENCES_INIT_SETTINGS_1D)
                && WorkflowActionUtils.hasRight(user, WorkflowActionUtils.PRESENCES_INIT_POPUP);
    }
}
