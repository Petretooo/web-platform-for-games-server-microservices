package userserivice.dto;

import java.util.Set;

import userserivice.model.Role;
import userserivice.model.User;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * INTERNAL transport object carrying the user INCLUDING the password hash, so
 * security-service can run BCrypt authentication against it. Only served on
 * /api/v1/users/internal/** which the api-gateway blocks from outside; all
 * service-to-service calls reach it via Eureka (http://user-service/...).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserCredentialsDto {

	private String userId;

	private String username;

	private String email;

	private String password;

	private Set<Role> roles;

	public static UserCredentialsDto from(User user) {
		UserCredentialsDto dto = new UserCredentialsDto();
		dto.setUserId(user.getUserId());
		dto.setUsername(user.getUsername());
		dto.setEmail(user.getEmail());
		dto.setPassword(user.getPassword());
		dto.setRoles(user.getRoles());
		return dto;
	}
}