export function taskStats(project: {
  collabMode: string;
  tasks: { assigneeType: string; isDone: boolean }[];
}) {
  const type = project.collabMode === 'SOLO_AGENTS' ? 'AGENT' : 'HUMAN';
  const visible = project.tasks.filter(task => task.assigneeType === type);
  const taskCount = visible.length;
  const doneCount = visible.filter(task => task.isDone).length;
  const progress = taskCount ? Math.round(doneCount * 100 / taskCount) : 0;
  return { taskCount, doneCount, progress };
}
