package fr.openent.viescolaire.security;

import fr.openent.viescolaire.core.constants.Field;
import fr.openent.viescolaire.helper.FutureHelper;
import fr.wseduc.webutils.http.Binding;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Promise;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.core.logging.Logger;
import io.vertx.core.logging.LoggerFactory;
import org.entcore.common.http.filter.ResourcesProvider;
import org.entcore.common.neo4j.Neo4j;
import org.entcore.common.neo4j.Neo4jResult;
import org.entcore.common.user.DefaultFunctions;
import org.entcore.common.user.UserInfos;

import java.util.Optional;

public class ResetInitRight implements ResourcesProvider {
    private static final Logger log = LoggerFactory.getLogger(ResetInitRight.class);

    @Override
    public void authorize(HttpServerRequest resourceRequest, Binding binding, UserInfos user, Handler<Boolean> handler) {
        final String structureId = WorkflowActionUtils.getParamStructure(resourceRequest);
        if (structureId == null || !user.getStructures().contains(structureId)
                || !WorkflowActionUtils.hasRight(user, WorkflowActionUtils.PRESENCES_INIT_RESET)
                || !WorkflowActionUtils.hasRight(user, WorkflowActionUtils.PRESENCES_INIT_SETTINGS_1D)
                || !isAdmlOfStructure(user, structureId)) {
            handler.handle(false);
            return;
        }
        hasResetRightsInStructure(user.getUserId(), structureId)
                .onSuccess(handler::handle)
                .onFailure(err -> {
                    log.error(String.format("[Viescolaire@%s::authorize] Failed to check reset rights in structure %s: %s",
                            this.getClass().getSimpleName(), structureId, err.getMessage()));
                    handler.handle(false);
                });
    }

    protected Future<Boolean> hasResetRightsInStructure(String userId, String structureId) {
        Promise<JsonObject> promise = Promise.promise();
        JsonArray actions = new JsonArray()
                .add(WorkflowActionUtils.PRESENCES_INIT_RESET)
                .add(WorkflowActionUtils.PRESENCES_INIT_SETTINGS_1D);
        String query = "MATCH (:User {id: {userId}})-[:IN]->(g:Group)-[:AUTHORIZED]->(:Role)-[:AUTHORIZE]->(a:Action) " +
                "WHERE a.displayName IN {actions} " +
                "AND ((g)-[:DEPENDS]->(:Structure {id: {structureId}}) " +
                "OR (g)-[:DEPENDS]->(:Class)-[:BELONGS]->(:Structure {id: {structureId}})) " +
                "RETURN count(DISTINCT a.displayName) = size({actions}) AS authorized";
        JsonObject params = new JsonObject()
                .put(Field.USERID, userId)
                .put(Field.STRUCTUREID, structureId)
                .put(Field.ACTIONS, actions);
        Neo4j.getInstance().execute(query, params, Neo4jResult.validUniqueResultHandler(FutureHelper.handlerEitherPromise(promise)));
        return promise.future().map(result -> result.getBoolean("authorized", false));
    }

    private static boolean isAdmlOfStructure(UserInfos user, String structureId) {
        return Optional.ofNullable(user.getFunctions())
                .map(functions -> functions.get(DefaultFunctions.ADMIN_LOCAL))
                .map(UserInfos.Function::getScope)
                .map(scope -> scope.contains(structureId))
                .orElse(false);
    }
}
