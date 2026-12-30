(* What depends on time and on the outside: commands that the Toolbox sends to tlapm, signals, and time limits. Runs tlapm and
   its port with provers that never answer (see STLA_HANG in `prover.ml`), does something when a certain message appears,
   and compares what they write, how they end, and whether they stopped the provers.

   commands [-w DIR] [-k] REFERENCE PORT [SCENE...]

   When a scene is not the same, the first lines that differ are printed. Some scenes depend on how busy the machine is, so the reference
   compared with itself says how often that happens without the port.
   The variables of `prover.ml` have to be set. *)

let dir = ref "commands.out"
let keep = ref false
let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error _ -> ""
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)

let rec remove f =
  match Unix.lstat f with
  | { Unix.st_kind = Unix.S_DIR; _ } -> Array.iter (fun x -> remove (Filename.concat f x)) (Sys.readdir f); Unix.rmdir f
  | _ -> Sys.remove f
  | exception Unix.Unix_error _ -> ()

let input = {|---- MODULE Hang ----
EXTENDS Integers, TLAPS
CONSTANTS P
THEOREM One == 1 + 1 = 2 BY Z3
THEOREM Two == "HANGS" = "x" BY Z3
THEOREM Three == P => P BY Zenon
THEOREM Four == "HANGS" # "y" BY Z3
THEOREM Five == 2 + 2 = 4 BY Z3
THEOREM Six == P => "HANGS" # "z" OBVIOUS
====
|}

type action = Send of string | Close | Signal of int | Pause of float

let toolbox = [ "--toolbox"; "0"; "0"; "--toolbox-vsn"; "2" ]
let one = [ "--threads"; "1" ]
let busy n = Printf.sprintf "@!!id:%d\n@!!loc:[^\n]*\n@!!status:being proved" n

(** Name, options, and what to do when a text appears. The Toolbox ends one prover with "stop 3" and all with "kill". *)
let scenes =
  let short = [ "--stretch"; "0.2" ] in
  [ "time limits", one @ short, [];
    "time limits, for the Toolbox", toolbox @ one @ short, [];
    "time limits, two provers", toolbox @ [ "--threads"; "2" ] @ short, [];
    "stop one", toolbox @ one @ short, [ busy 3, [ Send "stop 3\n" ] ];
    "stop each", toolbox @ one, [ busy 3, [ Send "stop 3\n" ]; busy 7, [ Send "stop 7\n" ]; busy 11, [ Send "stop 11\n" ]; "@!!id:11\n@!!loc:[^\n]*\n@!!status:being proved\n@!!prover:zenon", [ Send "stop 11\n" ] ];
    "stop in pieces", toolbox @ one @ short, [ busy 3, [ Send "sto"; Pause 0.2; Send "p 3\nstop"; Pause 0.2; Send " 77\n" ] ];
    "stop what has not begun", toolbox @ one @ short, [ busy 3, [ Send "stop 9\nstop 7\n" ] ];
    "stop one of two", toolbox @ [ "--threads"; "2" ] @ short, [ busy 7, [ Send "stop 7\n" ] ];
    "kill", toolbox @ one, [ busy 3, [ Send "kill\n" ] ];
    "kill two provers", toolbox @ [ "--threads"; "2" ], [ busy 7, [ Send "kill\n" ] ];
    "nonsense", toolbox @ one @ short, [ busy 3, [ Send "hello\n\nstop\nstop x\nstop 3x\n" ] ];
    "end of the input", toolbox @ one @ short, [ busy 3, [ Close ] ];
    "kill without an end of the line", toolbox @ one, [ busy 3, [ Send "kill"; Close ] ];
    "commands without the Toolbox", one @ short, [ "", [ Send "kill\n" ] ];
    "interrupt", one, [ "", [ Pause 1.5; Signal Sys.sigint ] ];
    "interrupt, for the Toolbox", toolbox @ one, [ busy 3, [ Signal Sys.sigint ] ];
    "interrupt twice", toolbox @ one, [ busy 3, [ Signal Sys.sigint; Signal Sys.sigint ] ];
    "interrupt, said aloud", toolbox @ one @ [ "--verbose"; "--timing" ], [ busy 3, [ Signal Sys.sigint ] ];
    "terminate", toolbox @ one, [ busy 3, [ Signal Sys.sigterm ] ];
    "abort", toolbox @ one, [ busy 3, [ Signal Sys.sigabrt ] ];
    "hang up", toolbox @ one, [ busy 3, [ Signal Sys.sighup ] ] ]

let alive pid = match Unix.kill pid 0 with () -> true | exception Unix.Unix_error _ -> false

let run program options actions ~base =
  remove base;
  Sys.mkdir base 0o755;
  let file f = Filename.concat base f in
  Sys.mkdir (file "w") 0o755;
  write (file "w/Hang.tla") input;
  let out = Unix.openfile (file "out") [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC; Unix.O_APPEND ] 0o644 in
  let r, w = Unix.pipe ~cloexec:true () in
  let env = Array.append [| "STLA_CALLS=" ^ file "calls"; "STLA_HANG=HANGS"; "STLA_HUNG=" ^ file "hung" |] (Unix.environment ()) in
  let pid =
    match Unix.fork () with
    | 0 ->
        Sys.chdir (file "w");
        Unix.dup2 r Unix.stdin;
        Unix.dup2 out Unix.stdout;
        Unix.dup2 out Unix.stderr;
        (try Unix.execve program (Array.of_list ((program :: options) @ [ "--nofp"; "Hang.tla" ])) env with _ -> Unix._exit 126)
    | pid -> pid
  in
  List.iter Unix.close [ r; out ];
  let start = Unix.gettimeofday () in
  let closed = ref false in
  let close () = if not !closed then (closed := true; Unix.close w) in
  let act = function
    | Send s -> ( try ignore (Unix.write_substring w s 0 (String.length s)) with Unix.Unix_error _ -> ())
    | Close -> close ()
    | Signal n -> Unix.sleepf 0.05; (try Unix.kill pid n with Unix.Unix_error _ -> ())
    | Pause t -> Unix.sleepf t
  in
  let rec go actions =
    match Unix.waitpid [ Unix.WNOHANG ] pid with
    | 0, _ ->
        if Unix.gettimeofday () -. start > 90. then (Unix.kill pid Sys.sigkill; ignore (Unix.waitpid [] pid); "did not end")
        else begin
          Unix.sleepf 0.01;
          match actions with
          | (p, l) :: rest when (try ignore (Str.search_forward (Str.regexp p) (read (file "out")) 0); true with Not_found -> false) -> List.iter act l; go rest
          | l -> go l
        end
    | _, Unix.WEXITED n -> Printf.sprintf "exit %d" n
    | _, Unix.WSIGNALED n -> Printf.sprintf "signal %d" n
    | _, Unix.WSTOPPED _ -> "stopped"
  in
  let how = go actions in
  close ();
  let hung = List.filter_map int_of_string_opt (String.split_on_char '\n' (read (file "hung"))) in
  Unix.sleepf 0.3;
  let left = List.filter alive hung in
  List.iter (fun p -> try Unix.kill p Sys.sigkill with Unix.Unix_error _ -> ()) left;
  read (file "out"), Printf.sprintf "%s; %d provers hung, %d of them were left alone" how (List.length hung) (List.length left)

(** Times are not the same twice; neither are backtraces, which the port does not have. *)
let plain program s =
  let r p by s = Str.global_replace (Str.regexp p) by s in
  s
  |> Str.global_replace (Str.regexp_string (Filename.dirname (Filename.dirname program))) "HOME"
  |> r "time-used: [0-9.]+ ([0-9]+%)" "time-used: T"
  |> r "launched at [-0-9]+ [0-9:]+" "launched at T"
  |> r "[0-9]+\\.[0-9]+ *s?" "T"
  |> r "tlapm_[0-9a-f]+" "tlapm_X"
  |> r "^\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) .*\n" ""

(** The first lines that are not the same. *)
let difference a b =
  let rec go n = function
    | x :: a, y :: b when x = y -> go (n + 1) (a, b)
    | a, b ->
        let show = function [] -> "the end" | x :: _ -> Printf.sprintf "%S" x in
        Printf.sprintf "   line %d: %s in the reference, %s in the port" n (show a) (show b)
  in
  go 1 (String.split_on_char '\n' a, String.split_on_char '\n' b)

let () =
  Sys.set_signal Sys.sigpipe Sys.Signal_ignore;
  (* tlapm stops its provers with this signal. Who was started with `nohup` ignores it, and so would all of them. *)
  Sys.set_signal Sys.sighup Sys.Signal_default;
  let rec options = function "-w" :: d :: l -> dir := d; options l | "-k" :: l -> keep := true; options l | l -> l in
  match options (List.tl (Array.to_list Sys.argv)) with
  | reference :: port :: names ->
      let scenes = if names = [] then scenes else List.filter (fun (n, _, _) -> List.mem n names) scenes in
      if List.length scenes < List.length names then failwith "there is no such scene";
      if Filename.is_relative !dir then dir := Filename.concat (Sys.getcwd ()) !dir;
      let program p = let p = if Filename.is_relative p then Filename.concat (Sys.getcwd ()) p else p in if Sys.file_exists p then p else failwith ("there is no " ^ p) in
      let reference = program reference and port = program port in
      if not (Sys.file_exists !dir) then Sys.mkdir !dir 0o755;
      let same = ref 0 in
      List.iteri
        (fun i (name, opts, actions) ->
          let go side program = let o, e = run program opts actions ~base:(Filename.concat !dir (Printf.sprintf "%d.%s" i side)) in plain program o, e in
          let a = go "ref" reference in
          let b = go "prt" port in
          (* Two programs that both can't start would be the same, too. *)
          if String.starts_with ~prefix:"exit 126" (snd a) || fst a = "" then failwith ("the reference did not run in the scene " ^ name);
          if a = b then incr same;
          Printf.printf "%-7s %s: %s%s\n%!" (if a = b then "same" else "DIFFERS") name (snd a) (if snd a = snd b then "" else " / " ^ snd b);
          if fst a <> fst b then print_endline (difference (fst a) (fst b)))
        scenes;
      Printf.printf "%d scenes, %d the same\n" (List.length scenes) !same;
      if not !keep then remove !dir;
      exit (if !same = List.length scenes then 0 else 1)
  | _ -> prerr_endline "commands [-w DIR] [-k] REFERENCE PORT [SCENE...]"; exit 2
