import { test } from 'node:test';
import { deepStrictEqual } from 'node:assert';
import { taskStats } from '../src/services/taskStats';

test('only visible tasks affect the percentage', () => {
  const agents = [true, true, false].map(isDone => ({ assigneeType: 'AGENT', isDone }));
  const tasks = agents.concat({ assigneeType: 'HUMAN', isDone: false });
  deepStrictEqual(taskStats({ collabMode: 'SOLO_AGENTS', tasks }), { taskCount: 3, doneCount: 2, progress: 67 });
  deepStrictEqual(taskStats({ collabMode: 'TEAM', tasks }), { taskCount: 1, doneCount: 0, progress: 0 });
  deepStrictEqual(taskStats({ collabMode: 'TEAM', tasks: agents }), { taskCount: 0, doneCount: 0, progress: 0 });
});
