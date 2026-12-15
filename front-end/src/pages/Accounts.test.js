import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import Accounts from './Accounts';
import { api } from '../api/client';

jest.mock('../api/client', () => ({ api: jest.fn() }));
jest.mock('../api/goalsApi', () => ({ listGoals: jest.fn() }));
jest.mock('../components/Header', () => () => <div data-testid="header" />);

const accountId = 'aaaaaaaaaaaaaaaaaaaaaaaa';
const response = (body, ok = true, status = 200) => ({
  ok,
  status,
  json: jest.fn().mockResolvedValue(body),
});

function mockAccountApi(accounts) {
  api.mockImplementation((path, options = {}) => {
    if (path === '/accounts/listWithAllocations') return Promise.resolve(response({ data: accounts }));
    if (path === '/accounts/list') return Promise.resolve(response({ data: accounts }));
    if (path === '/accounts/create' && options.method === 'POST') {
      return Promise.resolve(response({ success: true }));
    }
    if (path === '/goals/list') return Promise.resolve(response({ data: [] }));
    if (path === '/transactions' || path === '/transactions/list') {
      return Promise.resolve(response({ data: [] }));
    }
    return Promise.resolve(response({ data: [] }));
  });
}

beforeEach(() => {
  api.mockReset();
});

test('renders accounts returned by the API', async () => {
  mockAccountApi([{ _id: accountId, name: 'Rainy Day', balance: 750 }]);
  render(<Accounts />);

  expect(await screen.findByText('Rainy Day')).toBeInTheDocument();
  expect(screen.getByText('Balance: $750.00')).toBeInTheDocument();
});

test('renders an empty account grid for an empty API result', async () => {
  mockAccountApi([]);
  const { container } = render(<Accounts />);

  await waitFor(() => expect(api).toHaveBeenCalledWith('/accounts/list'));
  expect(container.querySelector('.grid')).toBeEmptyDOMElement();
});

test('creates an account with the entered payload', async () => {
  mockAccountApi([{ _id: accountId, name: 'Existing', balance: 100 }]);
  render(<Accounts />);
  await screen.findByText('Existing');

  fireEvent.change(screen.getByPlaceholderText('Account name'), { target: { value: 'Vacation' } });
  fireEvent.change(screen.getByPlaceholderText('Initial amount (optional)'), { target: { value: '300' } });
  fireEvent.click(screen.getByRole('button', { name: 'Create' }));

  await waitFor(() => expect(api).toHaveBeenCalledWith('/accounts/create', expect.objectContaining({
    method: 'POST',
    body: { name: 'Vacation', type: 'savings', initialBalance: 300 },
  })));
});
