import { describe, expect, it } from 'vitest';
import { parseBlock } from './stream';

describe('parseBlock', () => {
  it('parses a named event with JSON data', () => {
    expect(parseBlock('event:price\ndata:{"price":199}')).toEqual({ event: 'price', data: { price: 199 } });
  });

  it('ignores comments and blocks without data', () => {
    expect(parseBlock(': keep-alive')).toBeNull();
    expect(parseBlock('event:hello')).toBeNull();
  });

  it('ignores malformed JSON', () => {
    expect(parseBlock('event:x\ndata:{oops')).toBeNull();
  });
});
