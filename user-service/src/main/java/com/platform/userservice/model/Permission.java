package com.platform.userservice.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * A platform permission: a named right granted to roles through the role_permission join.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Permission {

  /**
   * Generated UUID identifying the permission.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column
  private String permissionId;

  /**
   * The permission name.
   */
  @Column private String permission;
}
