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
  // Field name matches the type name on purpose: the getter is the JSON
  // key of the internal credentials wire contract (CI-04 PMD suppression).
  @SuppressWarnings("PMD.AvoidFieldNameMatchingTypeName")
  @Column
  private String permission;
}
