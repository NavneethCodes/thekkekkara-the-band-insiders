package com.thekkekkara.insiders.identity.service;

import java.util.List;

import com.thekkekkara.insiders.identity.domain.Role;

public interface RoleService {
    Role createRole(Role role);

    Role updateRole(Long bandIdLong, Long roleIdLong, String roleNameString, String roleDescriptionString);

    Role getRoleById(Long roleIdLong);

    List<Role> getRolesByBandId(Long bandIdLong);

    Role getRoleByBandIdAndRoleName(Long bandIdLong, String roleNameString);

    void deleteRole(Long roleIdLong);
}
