/**
 check if user permissions
 */
export const isAuth = (permissions: string[]): boolean => {
    if (!permissions || permissions.length === 0) {
        return false;
    }

    try {
        const permissionsJson = localStorage.getItem('permissions');
        if (!permissionsJson) return false;

        const localPermissions = JSON.parse(permissionsJson);
        if (!Array.isArray(localPermissions)) return false;

        return permissions.some(need => localPermissions.includes(need));
    } catch {
        return false;
    }
};