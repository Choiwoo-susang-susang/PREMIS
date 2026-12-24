export type Menu =
  | { label: string, path: string, children?: never }
  | { label: string, children: Menu[], path?: never }
