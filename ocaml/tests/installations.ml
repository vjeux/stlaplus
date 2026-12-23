(* Lets two installations of tlapm really prove modules, each with its own provers, and compares what becomes of every
   obligation: whether it is proved, by which prover, and if not, why. Time limits are part of that: a slower prover may not
   get to its answer, so what differs is listed with its reason.

   installations [-j JOBS] [-t SECONDS] [-w DIR] [-n SHOWN] [-k] REFERENCE PORT OPTIONS... -- MODULES...

   REFERENCE and PORT are the two tlapm programs, OPTIONS come in addition to those for messages. *)

let jobs = ref 4
let limit = ref 3600.
let dir = ref "installations.out"
let shown = ref 100
let keep = ref false
let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error _ -> ""
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)

let rec remove f =
  match Unix.lstat f with
  | { Unix.st_kind = Unix.S_DIR; _ } -> Array.iter (fun x -> remove (Filename.concat f x)) (Sys.readdir f); Unix.rmdir f
  | _ -> Sys.remove f
  | exception Unix.Unix_error _ -> ()

type run = { ended : string; wall : float; cpu : float; results : (int * (string * string * string * string)) list;  (** by number: place, status, prover, reason *) text : string }

(** The messages for the Toolbox: a list of fields for each. *)
let messages text =
  let field l = if String.length l > 3 && String.sub l 0 3 = "@!!" then match String.index_opt l ':' with Some k -> Some (String.sub l 3 (k - 3), String.sub l (k + 1) (String.length l - k - 1)) | None -> None else None in
  let rec go acc cur = function
    | [] -> List.rev acc
    | "@!!BEGIN" :: l -> go acc (Some []) l
    | "@!!END" :: l -> go (match cur with Some c -> List.rev c :: acc | None -> acc) None l
    | x :: l -> go acc (match cur, field x with Some c, Some f -> Some (f :: c) | c, _ -> c) l
  in
  go [] None (String.split_on_char '\n' text)

(** What became of each obligation in the end. *)
let results text =
  let t = Hashtbl.create 100 in
  List.iter
    (fun m ->
      let get k = try List.assoc k m with Not_found -> "" in
      match get "type", int_of_string_opt (get "id"), get "status" with
      | "obligation", Some id, s when s <> "to be proved" && s <> "being proved" && s <> "" -> Hashtbl.replace t id (get "loc", s, get "prover", get "reason")
      | _ -> ())
    (messages text);
  List.sort compare (Hashtbl.fold (fun k v l -> (k, v) :: l) t [])

let run program options input ~base =
  remove base;
  Sys.mkdir base 0o755;
  let work = Filename.concat base "w" in
  Sys.mkdir work 0o755;
  let from = Filename.dirname input in
  Array.iter (fun f -> if Filename.check_suffix f ".tla" then write (Filename.concat work f) (read (Filename.concat from f))) (Sys.readdir from);
  let out = Unix.openfile (Filename.concat base "out") [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC; Unix.O_APPEND ] 0o644 in
  let null = Unix.openfile "/dev/null" [ Unix.O_RDONLY ] 0 in
  let used () = let t = Unix.times () in t.tms_cutime +. t.tms_cstime in
  let start = Unix.gettimeofday () and before = used () in
  flush_all ();
  let pid =
    match Unix.fork () with
    | 0 ->
        Sys.chdir work;
        ignore (Unix.setsid ());
        Unix.dup2 null Unix.stdin;
        Unix.dup2 out Unix.stdout;
        Unix.dup2 out Unix.stderr;
        (try Unix.execv program (Array.of_list ((program :: "--toolbox" :: "0" :: "0" :: "--toolbox-vsn" :: "2" :: options) @ [ Filename.basename input ])) with _ -> Unix._exit 126)
    | pid -> pid
  in
  List.iter Unix.close [ out; null ];
  let rec wait () =
    match Unix.waitpid [ Unix.WNOHANG ] pid with
    | 0, _ -> if Unix.gettimeofday () -. start > !limit then (Unix.kill (-pid) Sys.sigkill; ignore (Unix.waitpid [] pid); "timeout") else (Unix.sleepf 0.01; wait ())
    | _, Unix.WEXITED n -> "exit " ^ string_of_int n
    | _, Unix.WSIGNALED n -> "signal " ^ string_of_int n
    | _, Unix.WSTOPPED _ -> "stopped"
  in
  let ended = wait () in
  let text = read (Filename.concat base "out") in
  { ended; wall = Unix.gettimeofday () -. start; cpu = used () -. before; results = results text; text }

(** Times are not the same twice, neither are the names of temporary files, and the port has no backtraces. *)
let plain program base s =
  let r p by s = Str.global_replace (Str.regexp p) by s in
  s
  |> Str.global_replace (Str.regexp_string base) "RUN"
  |> Str.global_replace (Str.regexp_string (Filename.dirname (Filename.dirname program))) "HOME"
  |> r "time-used: [0-9.]+ ([0-9]+%)" "time-used: T"
  |> r "launched at [-0-9]+ [0-9:]+" "launched at T"
  |> r "tlapm_[0-9a-f]+" "tlapm_X"
  |> r "^\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) .*\n" ""

let one i reference port options input =
  let base side = Filename.concat !dir (Printf.sprintf "%d.%s" i side) in
  let a = run reference options input ~base:(base "ref") in
  let b = run port options input ~base:(base "prt") in
  let lines = Buffer.create 100 in
  let status (_, s, _, _) = s and shown (_, s, p, r) = if r = "" then s ^ " by " ^ p else Printf.sprintf "%s by %s (%s)" s p r in
  let ids = List.sort_uniq compare (List.map fst a.results @ List.map fst b.results) in
  let same = ref 0 and way = ref 0 and differ = ref 0 in
  List.iter
    (fun id ->
      match List.assoc_opt id a.results, List.assoc_opt id b.results with
      | Some x, Some y when x = y -> incr same
      | Some x, Some y when status x = status y -> incr way; let (l, _, _, _) = x in Printf.bprintf lines "way\t%s\t%d\t%s\t%s\t%s\n" input id l (shown x) (shown y)
      | x, y ->
          incr differ;
          let l = match x, y with Some (l, _, _, _), _ | _, Some (l, _, _, _) -> l | _ -> "" in
          let s = function Some x -> shown x | None -> "nothing" in
          Printf.bprintf lines "result\t%s\t%d\t%s\t%s\t%s\n" input id l (s x) (s y))
    ids;
  let output = plain reference (base "ref") a.text = plain port (base "prt") b.text in
  if output && a.ended = b.ended && not !keep then List.iter (fun s -> remove (base s)) [ "ref"; "prt" ];
  Printf.sprintf "module\t%s\t%s\t%s\t%d\t%d\t%d\t%b\t%f\t%f\t%f\t%f\t%d\n%s" input a.ended b.ended !same !way !differ output a.wall b.wall a.cpu b.cpu i (Buffer.contents lines)

let () =
  let rec options = function
    | "-j" :: n :: l -> jobs := int_of_string n; options l
    | "-t" :: n :: l -> limit := float_of_string n; options l
    | "-w" :: d :: l -> dir := d; options l
    | "-n" :: n :: l -> shown := int_of_string n; options l
    | "-k" :: l -> keep := true; options l
    | l -> l
  in
  match options (List.tl (Array.to_list Sys.argv)) with
  | reference :: port :: rest ->
      let rec split acc = function "--" :: l -> List.rev acc, l | a :: l -> split (a :: acc) l | [] -> prerr_endline "no modules"; exit 2 in
      let args, files = split [] rest in
      let files = Array.of_list (if files = [ "-" ] then In_channel.input_lines stdin else files) in
      if Filename.is_relative !dir then dir := Filename.concat (Sys.getcwd ()) !dir;
      if not (Sys.file_exists !dir) then Sys.mkdir !dir 0o755;
      let results w = Filename.concat !dir (Printf.sprintf "worker%d" w) in
      let r, w = Unix.pipe () in
      let pids =
        List.init !jobs (fun k ->
            flush_all ();
            match Unix.fork () with
            | 0 ->
                Unix.close w;
                let b = Bytes.create 8 in
                Out_channel.with_open_bin (results k) (fun oc ->
                    while Unix.read r b 0 8 = 8 do
                      let i = int_of_string (String.trim (Bytes.to_string b)) in
                      output_string oc (one i reference port args files.(i));
                      flush oc
                    done);
                Unix._exit 0
            | pid -> pid)
      in
      Unix.close r;
      Array.iteri (fun i _ -> ignore (Unix.write_substring w (Printf.sprintf "%8d" i) 0 8)) files;
      Unix.close w;
      List.iter (fun p -> ignore (Unix.waitpid [] p)) pids;
      let sums = Hashtbl.create 10 in
      let get k = try Hashtbl.find sums k with Not_found -> 0. in
      let add k x = Hashtbl.replace sums k (x +. get k) in
      let left = ref !shown in
      let show f = Printf.ksprintf (fun s -> if !left > 0 then (decr left; print_string s)) f in
      List.iter
        (fun k ->
          List.iter
            (fun l ->
              match String.split_on_char '\t' l with
              | [ "module"; f; ea; eb; same; way; differ; output; wa; wb; ca; cb; _ ] ->
                  add "modules" 1.;
                  if ea <> eb then show "%s: %s, port %s\n" f ea eb;
                  if ea = eb && differ = "0" then add "same" 1.;
                  if ea = eb && output = "true" then add "output" 1.;
                  List.iter (fun (k, x) -> add k (float_of_string x)) [ "obligations same", same; "way", way; "differ", differ; "wall ref", wa; "wall port", wb; "cpu ref", ca; "cpu port", cb ]
              | [ kind; f; id; loc; a; b ] -> show "%s, obligation %s at %s: %s; port: %s%s\n" f id loc a b (if kind = "way" then " [same result]" else "")
              | _ -> ())
            (String.split_on_char '\n' (read (results k))))
        (List.init !jobs Fun.id);
      Printf.printf "%.0f modules: %.0f end the same way with the same obligations proved, %.0f of them with the same output\n" (get "modules") (get "same") (get "output");
      Printf.printf "%.0f obligations: %.0f the same in every respect, %.0f with the same result in another way, %.0f with another result\n" (get "obligations same" +. get "way" +. get "differ") (get "obligations same") (get "way") (get "differ");
      Printf.printf "time: reference %.0f s, port %.0f s; processor time with the provers: reference %.0f s, port %.0f s\n" (get "wall ref") (get "wall port") (get "cpu ref") (get "cpu port")
  | _ -> prerr_endline "installations [-j JOBS] [-t SECONDS] [-w DIR] [-n SHOWN] [-k] REFERENCE PORT OPTIONS... -- MODULES..."; exit 2
