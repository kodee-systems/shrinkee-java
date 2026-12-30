package com.shrinkee;

/** {@code GET /v1/whoami}. */
public final class Whoami {
    private final String userId;
    private final String apiKeyId;
    private final String accountId;
    private final String organization;
    private final String workspaceId;
    private final String workspaceName;

    Whoami(
            String userId,
            String apiKeyId,
            String accountId,
            String organization,
            String workspaceId,
            String workspaceName) {
        this.userId = userId;
        this.apiKeyId = apiKeyId;
        this.accountId = accountId;
        this.organization = organization;
        this.workspaceId = workspaceId;
        this.workspaceName = workspaceName;
    }

    /**
     * The user the key belongs to.
     *
     * @return the user id
     */
    public String getUserId() {
        return userId;
    }

    /**
     * The id of the key.
     *
     * @return the key id
     */
    public String getApiKeyId() {
        return apiKeyId;
    }

    /**
     * The billing account of the key.
     *
     * @return the account id
     */
    public String getAccountId() {
        return accountId;
    }

    /**
     * The organization of the key.
     *
     * @return the organization
     */
    public String getOrganization() {
        return organization;
    }

    /**
     * The workspace of the key.
     *
     * @return the workspace id
     */
    public String getWorkspaceId() {
        return workspaceId;
    }

    /**
     * The JSON field {@code workspaceName}; the workspace id when the API sent none.
     *
     * @return the workspace name
     */
    public String getWorkspaceName() {
        return workspaceName;
    }
}
