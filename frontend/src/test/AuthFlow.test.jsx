import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, act } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AuthProvider, useAuth } from '../context/AuthContext';
import AuthModal from '../components/AuthModal';
import { authApi } from '../api/authApi';
import { profileApi } from '../api/profileApi';

vi.mock('../api/authApi', () => ({
  authApi: {
    login: vi.fn(),
    register: vi.fn(),
  },
}));

vi.mock('../api/profileApi', () => ({
  profileApi: {
    getProfile: vi.fn(),
  },
}));

function AuthProbe() {
  const { isAuthenticated, user, logout, loading } = useAuth();
  return (
    <div>
      <span data-testid="loading">{String(loading)}</span>
      <span data-testid="auth">{isAuthenticated ? 'yes' : 'no'}</span>
      <span data-testid="user">{user?.name || 'none'}</span>
      <button type="button" onClick={logout}>Logout</button>
    </div>
  );
}

describe('Authentication Flow', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('logs in via AuthModal, persists token, and logs out cleanly', async () => {
    authApi.login.mockResolvedValue({
      token: 'jwt-123',
      id: 1,
      name: 'Alex Rivera',
      email: 'alex@test.edu',
      education: 'B.Tech',
      college: 'MIT',
    });

    const onClose = vi.fn();
    render(
      <AuthProvider>
        <AuthProbe />
        <AuthModal isOpen activeTab="login" onClose={onClose} />
      </AuthProvider>
    );

    const user = userEvent.setup();
    await user.type(screen.getByPlaceholderText('student@college.edu'), 'alex@test.edu');
    await user.type(screen.getByPlaceholderText('••••••••'), 'password123');
    const signInButtons = screen.getAllByRole('button', { name: 'Sign In' });
    await user.click(signInButtons[signInButtons.length - 1]);

    await waitFor(() => {
      expect(screen.getByTestId('auth')).toHaveTextContent('yes');
      expect(screen.getByTestId('user')).toHaveTextContent('Alex Rivera');
    });
    expect(localStorage.getItem('skillsift_token')).toBe('jwt-123');
    expect(onClose).toHaveBeenCalled();

    await user.click(screen.getByRole('button', { name: 'Logout' }));
    expect(screen.getByTestId('auth')).toHaveTextContent('no');
    expect(localStorage.getItem('skillsift_token')).toBeNull();
  });

  it('shows backend error message on invalid credentials', async () => {
    authApi.login.mockRejectedValue({
      response: { status: 401, data: { message: 'Invalid email or password' } },
    });

    render(
      <AuthProvider>
        <AuthModal isOpen activeTab="login" onClose={vi.fn()} />
      </AuthProvider>
    );

    const user = userEvent.setup();
    await user.type(screen.getByPlaceholderText('student@college.edu'), 'bad@test.edu');
    await user.type(screen.getByPlaceholderText('••••••••'), 'wrongpass');
    const signInButtons = screen.getAllByRole('button', { name: 'Sign In' });
    await user.click(signInButtons[signInButtons.length - 1]);

    expect(await screen.findByText('Invalid email or password')).toBeInTheDocument();
  });

  it('restores and validates session on mount, and clears expired token on 401', async () => {
    localStorage.setItem('skillsift_token', 'expired-token');
    localStorage.setItem('skillsift_user', JSON.stringify({ name: 'Stale User' }));
    profileApi.getProfile.mockRejectedValue({ response: { status: 401 } });

    render(
      <AuthProvider>
        <AuthProbe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('loading')).toHaveTextContent('false');
      expect(screen.getByTestId('auth')).toHaveTextContent('no');
    });
    expect(localStorage.getItem('skillsift_token')).toBeNull();
  });

  it('clears auth state when auth:unauthorized event fires', async () => {
    localStorage.setItem('skillsift_token', 'valid-token');
    localStorage.setItem('skillsift_user', JSON.stringify({ name: 'Alex' }));
    profileApi.getProfile.mockResolvedValue({
      id: 1,
      name: 'Alex',
      email: 'alex@test.edu',
    });

    render(
      <AuthProvider>
        <AuthProbe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('auth')).toHaveTextContent('yes');
    });

    act(() => {
      window.dispatchEvent(new CustomEvent('auth:unauthorized'));
    });

    await waitFor(() => {
      expect(screen.getByTestId('auth')).toHaveTextContent('no');
    });
  });
});
