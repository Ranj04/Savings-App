import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import GoalsPage from './Goals';
import { api } from '../api/client';

jest.mock('../api/client', () => ({ api: jest.fn() }));
jest.mock('../api/goalsApi', () => ({ listGoals: jest.fn() }));
jest.mock('../components/Header', () => () => <div data-testid="header" />);

const accountId = 'aaaaaaaaaaaaaaaaaaaaaaaa';
const goalId = 'bbbbbbbbbbbbbbbbbbbbbbbb';
const response = (body, ok = true, status = 200) => ({
  ok,
  status,
  json: jest.fn().mockResolvedValue(body),
  text: jest.fn().mockResolvedValue(''),
});

function mockLists(goals) {
  api.mockImplementation((path, options = {}) => {
    if (path === '/accounts/list') {
      return Promise.resolve(response({ data: [{ _id: accountId, name: 'Primary', balance: 500 }] }));
    }
    if (path === '/goals/list') return Promise.resolve(response({ data: goals }));
    if (path === '/goals/create' && options.method === 'POST') {
      return Promise.resolve(response({ success: true }));
    }
    return Promise.resolve(response({ data: [] }));
  });
}

beforeEach(() => {
  api.mockReset();
});

test('renders goals returned by the API', async () => {
  mockLists([{ _id: goalId, accountId, name: 'Japan', allocatedAmount: 125, targetAmount: 1000 }]);
  render(<GoalsPage />);

  expect(await screen.findByText('Japan')).toBeInTheDocument();
  expect(screen.getByText('$125.00')).toBeInTheDocument();
  expect(screen.getByText('$1,000.00')).toBeInTheDocument();
});

test('renders the empty state', async () => {
  mockLists([]);
  render(<GoalsPage />);

  expect(await screen.findByText(/No goals yet/i)).toBeInTheDocument();
});

test('creates a goal with the entered payload', async () => {
  mockLists([]);
  render(<GoalsPage />);
  await screen.findByRole('option', { name: /Primary/ });

  fireEvent.change(screen.getByPlaceholderText('Goal name'), { target: { value: 'Emergency fund' } });
  fireEvent.change(screen.getByPlaceholderText('Target (optional)'), { target: { value: '2500' } });
  fireEvent.click(screen.getByRole('button', { name: 'Create' }));

  await waitFor(() => expect(api).toHaveBeenCalledWith('/goals/create', expect.objectContaining({
    method: 'POST',
    body: { accountName: 'Primary', goalName: 'Emergency fund', targetAmount: 2500 },
  })));
});
