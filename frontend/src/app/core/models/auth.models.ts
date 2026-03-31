/**
 * TypeScript interfaces that mirror the Spring Boot DTOs.
 * Keeping these in a central models file means a single update point if the API changes.
 */

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;     // Seconds until access token expires
  userId: string;
  username: string;
  email: string;
  role: 'ROLE_USER' | 'ROLE_ADMIN';
}

export interface RefreshTokenRequest {
  refreshToken: string;
}

/**
 * The decoded JWT payload shape.
 * Used when we need to read claims without a server round-trip.
 */
export interface JwtPayload {
  sub: string;           // Email
  role: string;
  userId: string;
  iat: number;
  exp: number;
}

/**
 * The current user state held in the AuthService.
 * Derived from AuthResponse and stored in localStorage.
 */
export interface CurrentUser {
  userId: string;
  username: string;
  email: string;
  role: 'ROLE_USER' | 'ROLE_ADMIN';
  accessToken: string;
  refreshToken: string;
  expiresAt: number;     // Unix timestamp (ms) when access token expires
}
