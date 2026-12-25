------------------------------- MODULE Store -------------------------------
(***************************************************************************)
(* The store of the spec compiler with several workers.  They search a     *)
(* graph level by level.  What they find are rows, and one table says      *)
(* which rows there are: a place of it changes only once, from empty to    *)
(* the number of a row, and in one step (compare and swap).                *)
(*                                                                         *)
(* Some work needs all rows for itself: writing all of them again in a     *)
(* wider layout with another hash, or giving everything to TLC, after      *)
(* which the workers go on with TLC's own queue and set.  Any worker may   *)
(* ask for it, also in the middle of a state.  The main thread may stop    *)
(* the workers between two states for a checkpoint.                        *)
(***************************************************************************)
EXTENDS Naturals, Sequences, FiniteSets, TLC

CONSTANTS Worker,    \* a set of numbers from 1 on
          Node,      \* 1 .. some number; the search begins at 1
          Graphs,    \* the graphs to look at, functions from nodes to sets of nodes
          Chunk,     \* so many rows does a worker take at once
          Changes    \* so often does somebody need all rows for himself

Slot == 0 .. Cardinality(Node)
Hash(n, layout) == IF layout % 2 = 0 THEN 0 ELSE n % Cardinality(Slot)
Next1(p) == (p + 1) % Cardinality(Slot)

RECURSIVE Reach(_, _)
Reach(g, s) == LET t == s \cup (UNION {g[n] : n \in s}) IN IF t = s THEN s ELSE Reach(g, t)
\* The nodes at each distance: Ring(g, 1) is the start.
RECURSIVE Ball(_, _)
Ball(g, d) == IF d = 1 THEN {1} ELSE Ball(g, d - 1) \cup (UNION {g[n] : n \in Ball(g, d - 1)})
Distance(g, n) == CHOOSE d \in 1 .. Cardinality(Node) : n \in Ball(g, d) /\ \A e \in 1 .. d - 1 : n \notin Ball(g, e)

RECURSIVE Concat(_, _)
Concat(f, s) == IF s = {} THEN << >> ELSE LET w == CHOOSE x \in s : \A y \in s : x <= y IN f[w] \o Concat(f, s \ {w})
Range(s) == {s[i] : i \in 1 .. Len(s)}

\* A table that has all rows of the old one, by the hash of another layout.
RECURSIVE Fill(_, _, _, _)
Fill(t, rows, row, layout) ==
  IF rows = {} THEN t
  ELSE LET r == CHOOSE x \in rows : TRUE
           RECURSIVE Free(_)
           Free(p) == IF t[p] = 0 THEN p ELSE Free(Next1(p))
       IN Fill([t EXCEPT ![Free(Hash(row[r].node, layout))] = r], rows \ {r}, row, layout)

(* --algorithm Store {
variables
  graph \in Graphs,
  \* The rows, and the table. The first row is the initial state.
  row = << [node |-> 1, level |-> 1, from |-> 0] >>,
  layout = 0, table = [p \in Slot |-> IF p = Hash(1, 0) THEN 1 ELSE 0],
  \* Rows of this level that nobody has taken; rows that a worker has taken; rows that it has found.
  work = << 1 >>, level = 1, todo = [w \in Worker |-> << >>], later = [w \in Worker |-> << >>],
  \* "search": the store is in use; "over": it has done all; "left": everything was given to TLC.
  mode = "search",
  \* Workers that touch rows; workers that are not between two states; those that wait at the end of the level.
  running = 0, busy = 0, waiting = {},
  \* Somebody wants to be alone, or is; the main thread wants to stop the search; somebody changes everything.
  alone = FALSE, pause = FALSE, moving = FALSE,
  \* What TLC has got: its set and its queue, and the workers that find it empty.
  set = {}, queue = << >>, idle = {},
  \* For the properties.
  times = [n \in Node |-> 0], count = 0, changes = 0;

define {
  InTable == {table[p] : p \in Slot} \ {0}
  Open == Range(work) \cup (UNION {Range(todo[w]) : w \in Worker}) \cup (UNION {Range(later[w]) : w \in Worker})
}

macro park() { running := running - 1; }

process (w \in Worker)
variables cur = 0, rest = {}, node = 0, q = 0, place = 0;
{
Start:
  await ~alone /\ ~pause; running := running + 1; busy := busy + 1;
Loop:
  while (mode = "search") {
  Poll:
    if (alone \/ pause) {
      running := running - 1; busy := busy - 1;
    Parked:
      await ~alone /\ ~pause; running := running + 1; busy := busy + 1;
    };
  Take:
    if (mode # "search") { goto Loop; }
    else if (todo[self] # << >>) {
      assert ~moving;
      cur := row[Head(todo[self])].node; q := Head(todo[self]); todo[self] := Tail(todo[self]);
      rest := graph[cur]; times[cur] := times[cur] + 1;
    }
    else if (work # << >>) {
      todo[self] := SubSeq(work, 1, IF Len(work) < Chunk THEN Len(work) ELSE Chunk);
      work := SubSeq(work, Chunk + 1, Len(work));
      goto Loop;
    }
    else {
      \* The end of the level. The last one that comes here makes the next one.
      running := running - 1; busy := busy - 1;
      if (waiting \cup {self} = Worker) {
        waiting := {};
        if (\A v \in Worker : later[v] = << >>) { mode := "over"; }
        else { work := Concat(later, Worker); later := [v \in Worker |-> << >>]; level := level + 1; };
      }
      else { waiting := waiting \cup {self}; };
    Barrier:
      await self \notin waiting /\ ~alone /\ ~pause; running := running + 1; busy := busy + 1;
      goto Loop;
    };
  Successors:
    while (rest # {}) {
      with (n \in rest) { node := n; rest := rest \ {n}; }; count := count + 1;
    Ask:
      either { skip; }
      or {
        await changes < Changes; changes := changes + 1;
      Want:
        if (alone) {
          running := running - 1;
        Again:
          await ~alone; running := running + 1; goto Want;
        }
        else { alone := TRUE; };
      Quiet:
        await running = 1;
        if (mode = "search") { moving := TRUE; };
      Change:
        if (moving) {
          either { layout := layout + 1; table := Fill([x \in Slot |-> 0], InTable, row, layout); }
          or {
            set := {row[r].node : r \in InTable};
            \* TLC's queue gets all that is open, this level first.
            queue := [i \in 1 .. Len(Concat(todo, Worker) \o work \o Concat(later, Worker)) |-> row[(Concat(todo, Worker) \o work \o Concat(later, Worker))[i]].node];
            todo := [v \in Worker |-> << >>]; work := << >>; later := [v \in Worker |-> << >>]; waiting := {}; mode := "left";
          };
        };
        moving := FALSE; alone := FALSE;
      };
    Look:
      if (mode = "left") {
        if (node \notin set) { set := set \cup {node}; queue := Append(queue, node); };
      }
      else {
        assert ~moving;
        if (place = 0) { row := Append(row, [node |-> node, level |-> level + 1, from |-> q]); place := Len(row); }
        else { row[place] := [node |-> node, level |-> level + 1, from |-> q]; };
        cur := Hash(node, layout);
      Probe:
        assert ~moving;
        if (table[cur] = 0) {
        Swap:
          assert ~moving;
          if (table[cur] = 0) { table[cur] := place; later[self] := Append(later[self], place); place := 0; }
          else { goto Probe; };
        }
        else if (row[table[cur]].node # node) { cur := Next1(cur); goto Probe; };
      };
    };
  };
  running := running - 1; busy := busy - 1;
TLC:
  while (mode = "left") {
  Dequeue:
    either {
      await queue # << >> /\ ~pause; node := Head(queue); queue := Tail(queue); rest := graph[node]; times[node] := times[node] + 1; idle := idle \ {self};
    Put:
      while (rest # {}) {
        with (n \in rest) {
          rest := rest \ {n}; count := count + 1;
          if (n \notin set) { set := set \cup {n}; queue := Append(queue, n); };
        };
      };
    }
    or { await queue = << >>; idle := idle \cup {self}; 
    Empty:
      await idle = Worker \/ queue # << >>; if (idle = Worker) { goto Done; } else { idle := idle \ {self}; };
    };
  };
}

process (main = 0)
variables saved = {}, open = {};
{
Main:
  either { skip; }
  or {
    pause := TRUE;
  Still:
    await busy = 0 \/ mode = "left";
    if (mode # "left") {
      saved := {row[r].node : r \in InTable}; open := {row[r].node : r \in Open};
      \* Whoever goes on from this checkpoint finds everything.
      assert \A n \in saved \ open : graph[n] \subseteq saved;
      assert open \subseteq saved;
    };
  Go:
    pause := FALSE;
  };
}
} *)
\* BEGIN TRANSLATION (chksum(pcal) = "40dd39a4" /\ chksum(tla) = "fc7ef250")
VARIABLES pc, graph, row, layout, table, work, level, todo, later, mode, 
          running, busy, waiting, alone, pause, moving, set, queue, idle, 
          times, count, changes

(* define statement *)
InTable == {table[p] : p \in Slot} \ {0}
Open == Range(work) \cup (UNION {Range(todo[w]) : w \in Worker}) \cup (UNION {Range(later[w]) : w \in Worker})

VARIABLES cur, rest, node, q, place, saved, open

vars == << pc, graph, row, layout, table, work, level, todo, later, mode, 
           running, busy, waiting, alone, pause, moving, set, queue, idle, 
           times, count, changes, cur, rest, node, q, place, saved, open >>

ProcSet == (Worker) \cup {0}

Init == (* Global variables *)
        /\ graph \in Graphs
        /\ row = << [node |-> 1, level |-> 1, from |-> 0] >>
        /\ layout = 0
        /\ table = [p \in Slot |-> IF p = Hash(1, 0) THEN 1 ELSE 0]
        /\ work = << 1 >>
        /\ level = 1
        /\ todo = [w \in Worker |-> << >>]
        /\ later = [w \in Worker |-> << >>]
        /\ mode = "search"
        /\ running = 0
        /\ busy = 0
        /\ waiting = {}
        /\ alone = FALSE
        /\ pause = FALSE
        /\ moving = FALSE
        /\ set = {}
        /\ queue = << >>
        /\ idle = {}
        /\ times = [n \in Node |-> 0]
        /\ count = 0
        /\ changes = 0
        (* Process w *)
        /\ cur = [self \in Worker |-> 0]
        /\ rest = [self \in Worker |-> {}]
        /\ node = [self \in Worker |-> 0]
        /\ q = [self \in Worker |-> 0]
        /\ place = [self \in Worker |-> 0]
        (* Process main *)
        /\ saved = {}
        /\ open = {}
        /\ pc = [self \in ProcSet |-> CASE self \in Worker -> "Start"
                                        [] self = 0 -> "Main"]

Start(self) == /\ pc[self] = "Start"
               /\ ~alone /\ ~pause
               /\ running' = running + 1
               /\ busy' = busy + 1
               /\ pc' = [pc EXCEPT ![self] = "Loop"]
               /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                               later, mode, waiting, alone, pause, moving, set, 
                               queue, idle, times, count, changes, cur, rest, 
                               node, q, place, saved, open >>

Loop(self) == /\ pc[self] = "Loop"
              /\ IF mode = "search"
                    THEN /\ pc' = [pc EXCEPT ![self] = "Poll"]
                         /\ UNCHANGED << running, busy >>
                    ELSE /\ running' = running - 1
                         /\ busy' = busy - 1
                         /\ pc' = [pc EXCEPT ![self] = "TLC"]
              /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                              later, mode, waiting, alone, pause, moving, set, 
                              queue, idle, times, count, changes, cur, rest, 
                              node, q, place, saved, open >>

Poll(self) == /\ pc[self] = "Poll"
              /\ IF alone \/ pause
                    THEN /\ running' = running - 1
                         /\ busy' = busy - 1
                         /\ pc' = [pc EXCEPT ![self] = "Parked"]
                    ELSE /\ pc' = [pc EXCEPT ![self] = "Take"]
                         /\ UNCHANGED << running, busy >>
              /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                              later, mode, waiting, alone, pause, moving, set, 
                              queue, idle, times, count, changes, cur, rest, 
                              node, q, place, saved, open >>

Parked(self) == /\ pc[self] = "Parked"
                /\ ~alone /\ ~pause
                /\ running' = running + 1
                /\ busy' = busy + 1
                /\ pc' = [pc EXCEPT ![self] = "Take"]
                /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                                later, mode, waiting, alone, pause, moving, 
                                set, queue, idle, times, count, changes, cur, 
                                rest, node, q, place, saved, open >>

Take(self) == /\ pc[self] = "Take"
              /\ IF mode # "search"
                    THEN /\ pc' = [pc EXCEPT ![self] = "Loop"]
                         /\ UNCHANGED << work, level, todo, later, mode, 
                                         running, busy, waiting, times, cur, 
                                         rest, q >>
                    ELSE /\ IF todo[self] # << >>
                               THEN /\ Assert(~moving, 
                                              "Failure of assertion at line 88, column 7.")
                                    /\ cur' = [cur EXCEPT ![self] = row[Head(todo[self])].node]
                                    /\ q' = [q EXCEPT ![self] = Head(todo[self])]
                                    /\ todo' = [todo EXCEPT ![self] = Tail(todo[self])]
                                    /\ rest' = [rest EXCEPT ![self] = graph[cur'[self]]]
                                    /\ times' = [times EXCEPT ![cur'[self]] = times[cur'[self]] + 1]
                                    /\ pc' = [pc EXCEPT ![self] = "Successors"]
                                    /\ UNCHANGED << work, level, later, mode, 
                                                    running, busy, waiting >>
                               ELSE /\ IF work # << >>
                                          THEN /\ todo' = [todo EXCEPT ![self] = SubSeq(work, 1, IF Len(work) < Chunk THEN Len(work) ELSE Chunk)]
                                               /\ work' = SubSeq(work, Chunk + 1, Len(work))
                                               /\ pc' = [pc EXCEPT ![self] = "Loop"]
                                               /\ UNCHANGED << level, later, 
                                                               mode, running, 
                                                               busy, waiting >>
                                          ELSE /\ running' = running - 1
                                               /\ busy' = busy - 1
                                               /\ IF waiting \cup {self} = Worker
                                                     THEN /\ waiting' = {}
                                                          /\ IF \A v \in Worker : later[v] = << >>
                                                                THEN /\ mode' = "over"
                                                                     /\ UNCHANGED << work, 
                                                                                     level, 
                                                                                     later >>
                                                                ELSE /\ work' = Concat(later, Worker)
                                                                     /\ later' = [v \in Worker |-> << >>]
                                                                     /\ level' = level + 1
                                                                     /\ mode' = mode
                                                     ELSE /\ waiting' = (waiting \cup {self})
                                                          /\ UNCHANGED << work, 
                                                                          level, 
                                                                          later, 
                                                                          mode >>
                                               /\ pc' = [pc EXCEPT ![self] = "Barrier"]
                                               /\ todo' = todo
                                    /\ UNCHANGED << times, cur, rest, q >>
              /\ UNCHANGED << graph, row, layout, table, alone, pause, moving, 
                              set, queue, idle, count, changes, node, place, 
                              saved, open >>

Barrier(self) == /\ pc[self] = "Barrier"
                 /\ self \notin waiting /\ ~alone /\ ~pause
                 /\ running' = running + 1
                 /\ busy' = busy + 1
                 /\ pc' = [pc EXCEPT ![self] = "Loop"]
                 /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                                 later, mode, waiting, alone, pause, moving, 
                                 set, queue, idle, times, count, changes, cur, 
                                 rest, node, q, place, saved, open >>

Successors(self) == /\ pc[self] = "Successors"
                    /\ IF rest[self] # {}
                          THEN /\ \E n \in rest[self]:
                                    /\ node' = [node EXCEPT ![self] = n]
                                    /\ rest' = [rest EXCEPT ![self] = rest[self] \ {n}]
                               /\ count' = count + 1
                               /\ pc' = [pc EXCEPT ![self] = "Ask"]
                          ELSE /\ pc' = [pc EXCEPT ![self] = "Loop"]
                               /\ UNCHANGED << count, rest, node >>
                    /\ UNCHANGED << graph, row, layout, table, work, level, 
                                    todo, later, mode, running, busy, waiting, 
                                    alone, pause, moving, set, queue, idle, 
                                    times, changes, cur, q, place, saved, open >>

Ask(self) == /\ pc[self] = "Ask"
             /\ \/ /\ TRUE
                   /\ pc' = [pc EXCEPT ![self] = "Look"]
                   /\ UNCHANGED changes
                \/ /\ changes < Changes
                   /\ changes' = changes + 1
                   /\ pc' = [pc EXCEPT ![self] = "Want"]
             /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                             later, mode, running, busy, waiting, alone, pause, 
                             moving, set, queue, idle, times, count, cur, rest, 
                             node, q, place, saved, open >>

Want(self) == /\ pc[self] = "Want"
              /\ IF alone
                    THEN /\ running' = running - 1
                         /\ pc' = [pc EXCEPT ![self] = "Again"]
                         /\ alone' = alone
                    ELSE /\ alone' = TRUE
                         /\ pc' = [pc EXCEPT ![self] = "Quiet"]
                         /\ UNCHANGED running
              /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                              later, mode, busy, waiting, pause, moving, set, 
                              queue, idle, times, count, changes, cur, rest, 
                              node, q, place, saved, open >>

Again(self) == /\ pc[self] = "Again"
               /\ ~alone
               /\ running' = running + 1
               /\ pc' = [pc EXCEPT ![self] = "Want"]
               /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                               later, mode, busy, waiting, alone, pause, 
                               moving, set, queue, idle, times, count, changes, 
                               cur, rest, node, q, place, saved, open >>

Quiet(self) == /\ pc[self] = "Quiet"
               /\ running = 1
               /\ IF mode = "search"
                     THEN /\ moving' = TRUE
                     ELSE /\ TRUE
                          /\ UNCHANGED moving
               /\ pc' = [pc EXCEPT ![self] = "Change"]
               /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                               later, mode, running, busy, waiting, alone, 
                               pause, set, queue, idle, times, count, changes, 
                               cur, rest, node, q, place, saved, open >>

Change(self) == /\ pc[self] = "Change"
                /\ IF moving
                      THEN /\ \/ /\ layout' = layout + 1
                                 /\ table' = Fill([x \in Slot |-> 0], InTable, row, layout')
                                 /\ UNCHANGED <<work, todo, later, mode, waiting, set, queue>>
                              \/ /\ set' = {row[r].node : r \in InTable}
                                 /\ queue' = [i \in 1 .. Len(Concat(todo, Worker) \o work \o Concat(later, Worker)) |-> row[(Concat(todo, Worker) \o work \o Concat(later, Worker))[i]].node]
                                 /\ todo' = [v \in Worker |-> << >>]
                                 /\ work' = << >>
                                 /\ later' = [v \in Worker |-> << >>]
                                 /\ waiting' = {}
                                 /\ mode' = "left"
                                 /\ UNCHANGED <<layout, table>>
                      ELSE /\ TRUE
                           /\ UNCHANGED << layout, table, work, todo, later, 
                                           mode, waiting, set, queue >>
                /\ moving' = FALSE
                /\ alone' = FALSE
                /\ pc' = [pc EXCEPT ![self] = "Look"]
                /\ UNCHANGED << graph, row, level, running, busy, pause, idle, 
                                times, count, changes, cur, rest, node, q, 
                                place, saved, open >>

Look(self) == /\ pc[self] = "Look"
              /\ IF mode = "left"
                    THEN /\ IF node[self] \notin set
                               THEN /\ set' = (set \cup {node[self]})
                                    /\ queue' = Append(queue, node[self])
                               ELSE /\ TRUE
                                    /\ UNCHANGED << set, queue >>
                         /\ pc' = [pc EXCEPT ![self] = "Successors"]
                         /\ UNCHANGED << row, cur, place >>
                    ELSE /\ Assert(~moving, 
                                   "Failure of assertion at line 144, column 9.")
                         /\ IF place[self] = 0
                               THEN /\ row' = Append(row, [node |-> node[self], level |-> level + 1, from |-> q[self]])
                                    /\ place' = [place EXCEPT ![self] = Len(row')]
                               ELSE /\ row' = [row EXCEPT ![place[self]] = [node |-> node[self], level |-> level + 1, from |-> q[self]]]
                                    /\ place' = place
                         /\ cur' = [cur EXCEPT ![self] = Hash(node[self], layout)]
                         /\ pc' = [pc EXCEPT ![self] = "Probe"]
                         /\ UNCHANGED << set, queue >>
              /\ UNCHANGED << graph, layout, table, work, level, todo, later, 
                              mode, running, busy, waiting, alone, pause, 
                              moving, idle, times, count, changes, rest, node, 
                              q, saved, open >>

Probe(self) == /\ pc[self] = "Probe"
               /\ Assert(~moving, 
                         "Failure of assertion at line 149, column 9.")
               /\ IF table[cur[self]] = 0
                     THEN /\ pc' = [pc EXCEPT ![self] = "Swap"]
                          /\ cur' = cur
                     ELSE /\ IF row[table[cur[self]]].node # node[self]
                                THEN /\ cur' = [cur EXCEPT ![self] = Next1(cur[self])]
                                     /\ pc' = [pc EXCEPT ![self] = "Probe"]
                                ELSE /\ pc' = [pc EXCEPT ![self] = "Successors"]
                                     /\ cur' = cur
               /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                               later, mode, running, busy, waiting, alone, 
                               pause, moving, set, queue, idle, times, count, 
                               changes, rest, node, q, place, saved, open >>

Swap(self) == /\ pc[self] = "Swap"
              /\ Assert(~moving, 
                        "Failure of assertion at line 152, column 11.")
              /\ IF table[cur[self]] = 0
                    THEN /\ table' = [table EXCEPT ![cur[self]] = place[self]]
                         /\ later' = [later EXCEPT ![self] = Append(later[self], place[self])]
                         /\ place' = [place EXCEPT ![self] = 0]
                         /\ pc' = [pc EXCEPT ![self] = "Successors"]
                    ELSE /\ pc' = [pc EXCEPT ![self] = "Probe"]
                         /\ UNCHANGED << table, later, place >>
              /\ UNCHANGED << graph, row, layout, work, level, todo, mode, 
                              running, busy, waiting, alone, pause, moving, 
                              set, queue, idle, times, count, changes, cur, 
                              rest, node, q, saved, open >>

TLC(self) == /\ pc[self] = "TLC"
             /\ IF mode = "left"
                   THEN /\ pc' = [pc EXCEPT ![self] = "Dequeue"]
                   ELSE /\ pc' = [pc EXCEPT ![self] = "Done"]
             /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                             later, mode, running, busy, waiting, alone, pause, 
                             moving, set, queue, idle, times, count, changes, 
                             cur, rest, node, q, place, saved, open >>

Dequeue(self) == /\ pc[self] = "Dequeue"
                 /\ \/ /\ queue # << >> /\ ~pause
                       /\ node' = [node EXCEPT ![self] = Head(queue)]
                       /\ queue' = Tail(queue)
                       /\ rest' = [rest EXCEPT ![self] = graph[node'[self]]]
                       /\ times' = [times EXCEPT ![node'[self]] = times[node'[self]] + 1]
                       /\ idle' = idle \ {self}
                       /\ pc' = [pc EXCEPT ![self] = "Put"]
                    \/ /\ queue = << >>
                       /\ idle' = (idle \cup {self})
                       /\ pc' = [pc EXCEPT ![self] = "Empty"]
                       /\ UNCHANGED <<queue, times, rest, node>>
                 /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                                 later, mode, running, busy, waiting, alone, 
                                 pause, moving, set, count, changes, cur, q, 
                                 place, saved, open >>

Put(self) == /\ pc[self] = "Put"
             /\ IF rest[self] # {}
                   THEN /\ \E n \in rest[self]:
                             /\ rest' = [rest EXCEPT ![self] = rest[self] \ {n}]
                             /\ count' = count + 1
                             /\ IF n \notin set
                                   THEN /\ set' = (set \cup {n})
                                        /\ queue' = Append(queue, n)
                                   ELSE /\ TRUE
                                        /\ UNCHANGED << set, queue >>
                        /\ pc' = [pc EXCEPT ![self] = "Put"]
                   ELSE /\ pc' = [pc EXCEPT ![self] = "TLC"]
                        /\ UNCHANGED << set, queue, count, rest >>
             /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                             later, mode, running, busy, waiting, alone, pause, 
                             moving, idle, times, changes, cur, node, q, place, 
                             saved, open >>

Empty(self) == /\ pc[self] = "Empty"
               /\ idle = Worker \/ queue # << >>
               /\ IF idle = Worker
                     THEN /\ pc' = [pc EXCEPT ![self] = "Done"]
                          /\ idle' = idle
                     ELSE /\ idle' = idle \ {self}
                          /\ pc' = [pc EXCEPT ![self] = "TLC"]
               /\ UNCHANGED << graph, row, layout, table, work, level, todo, 
                               later, mode, running, busy, waiting, alone, 
                               pause, moving, set, queue, times, count, 
                               changes, cur, rest, node, q, place, saved, open >>

w(self) == Start(self) \/ Loop(self) \/ Poll(self) \/ Parked(self)
              \/ Take(self) \/ Barrier(self) \/ Successors(self)
              \/ Ask(self) \/ Want(self) \/ Again(self) \/ Quiet(self)
              \/ Change(self) \/ Look(self) \/ Probe(self) \/ Swap(self)
              \/ TLC(self) \/ Dequeue(self) \/ Put(self) \/ Empty(self)

Main == /\ pc[0] = "Main"
        /\ \/ /\ TRUE
              /\ pc' = [pc EXCEPT ![0] = "Done"]
              /\ pause' = pause
           \/ /\ pause' = TRUE
              /\ pc' = [pc EXCEPT ![0] = "Still"]
        /\ UNCHANGED << graph, row, layout, table, work, level, todo, later, 
                        mode, running, busy, waiting, alone, moving, set, 
                        queue, idle, times, count, changes, cur, rest, node, q, 
                        place, saved, open >>

Still == /\ pc[0] = "Still"
         /\ busy = 0 \/ mode = "left"
         /\ IF mode # "left"
               THEN /\ saved' = {row[r].node : r \in InTable}
                    /\ open' = {row[r].node : r \in Open}
                    /\ Assert(\A n \in saved' \ open' : graph[n] \subseteq saved', 
                              "Failure of assertion at line 193, column 7.")
                    /\ Assert(open' \subseteq saved', 
                              "Failure of assertion at line 194, column 7.")
               ELSE /\ TRUE
                    /\ UNCHANGED << saved, open >>
         /\ pc' = [pc EXCEPT ![0] = "Go"]
         /\ UNCHANGED << graph, row, layout, table, work, level, todo, later, 
                         mode, running, busy, waiting, alone, pause, moving, 
                         set, queue, idle, times, count, changes, cur, rest, 
                         node, q, place >>

Go == /\ pc[0] = "Go"
      /\ pause' = FALSE
      /\ pc' = [pc EXCEPT ![0] = "Done"]
      /\ UNCHANGED << graph, row, layout, table, work, level, todo, later, 
                      mode, running, busy, waiting, alone, moving, set, queue, 
                      idle, times, count, changes, cur, rest, node, q, place, 
                      saved, open >>

main == Main \/ Still \/ Go

(* Allow infinite stuttering to prevent deadlock on termination. *)
Terminating == /\ \A self \in ProcSet: pc[self] = "Done"
               /\ UNCHANGED vars

Next == main
           \/ (\E self \in Worker: w(self))
           \/ Terminating

Spec == Init /\ [][Next]_vars

Termination == <>(\A self \in ProcSet: pc[self] = "Done")

\* END TRANSLATION 
=============================================================================
