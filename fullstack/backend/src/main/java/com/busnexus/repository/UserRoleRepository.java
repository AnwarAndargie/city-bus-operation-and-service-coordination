package com.busnexus.repository;

import com.busnexus.entity.UserRoleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface UserRoleRepository extends JpaRepository<UserRoleEntity, Long> {
    List<UserRoleEntity> findByUser_Id(Long userId);

    @Query("select ur.role.code from UserRoleEntity ur where ur.user.id = :userId")
    List<String> findRoleCodesByUserId(Long userId);
}
