(* Runs a program and its port on the same inputs and compares what they write and how they end.

   compare [-j JOBS] [-t SECONDS] [-w DIR] [-n NAME=TEXT] REFERENCE PORT ARGUMENTS... -- FILES...

   In the arguments {} stands for the input file, {o} for a file that the program writes and that is compared too.
   REFERENCE and PORT can have arguments of their own, separated by spaces. *)

let jobs = ref 8
let limit = ref 60.
let dir = ref "compare.out"
let show = ref 20

let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error _ -> "(no file)"

(** Processor time of the programs that ran so far. *)
let used () = let t = Unix.times () in t.tms_cutime +. t.tms_cstime

(** Runs a command; gives how it ended and the seconds of processor time it took. *)
let run cmd args ~input ~base =
  let subst a =
    let b = Buffer.create 50 in
    let n = String.length a in
    let rec go i =
      if i < n then
        if i + 2 <= n && String.sub a i 2 = "{}" then (Buffer.add_string b input; go (i + 2))
        else if i + 3 <= n && String.sub a i 3 = "{o}" then (Buffer.add_string b (base ^ ".file"); go (i + 3))
        else (Buffer.add_char b a.[i]; go (i + 1))
    in
    go 0;
    Buffer.contents b
  in
  let words = List.filter (( <> ) "") (String.split_on_char ' ' cmd) @ List.map subst args in
  let flags = [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC ] in
  let out = Unix.openfile (base ^ ".out") flags 0o644 and err = Unix.openfile (base ^ ".err") flags 0o644 in
  let null = Unix.openfile "/dev/null" [ Unix.O_RDONLY ] 0 in
  let start = Unix.gettimeofday () and before = used () in
  let pid = Unix.create_process (List.hd words) (Array.of_list words) null out err in
  List.iter Unix.close [ out; err; null ];
  let rec wait () =
    match Unix.waitpid [ Unix.WNOHANG ] pid with
    | 0, _ ->
        if Unix.gettimeofday () -. start > !limit then (Unix.kill pid Sys.sigkill; ignore (Unix.waitpid [] pid); "timeout")
        else (Unix.sleepf 0.002; wait ())
    | _, Unix.WEXITED n -> "exit " ^ string_of_int n
    | _, Unix.WSIGNALED n -> "signal " ^ string_of_int n
    | _, Unix.WSTOPPED n -> "stopped " ^ string_of_int n
  in
  let how = wait () in
  how, used () -. before

let one i reference port args input =
  let base side = Filename.concat !dir (Printf.sprintf "%d.%s" i side) in
  let a, ta = run reference args ~input ~base:(base "ref") in
  let b, tb = run port args ~input ~base:(base "port") in
  let same ext = read (base "ref" ^ ext) = read (base "port" ^ ext) in
  let file = List.exists (fun a -> a = "{o}") args in
  let diffs = List.concat [ (if a <> b then [ Printf.sprintf "%s instead of %s" b a ] else []); (if same ".out" then [] else [ "output" ]); (if same ".err" then [] else [ "errors" ]); (if (not file) || same ".file" then [] else [ "file" ]) ] in
  let verdict = if a = "timeout" || b = "timeout" then if a = b then "both" else if a = "timeout" then "ref" else "port" else if diffs = [] then "same" else "differ" in
  if verdict = "same" then List.iter (fun s -> List.iter (fun e -> try Sys.remove (base s ^ e) with Sys_error _ -> ()) [ ".out"; ".err"; ".file" ]) [ "ref"; "port" ];
  Printf.sprintf "%s\t%f\t%f\t%s\t%s" verdict ta tb input (String.concat ", " diffs)

let () =
  let rec options = function
    | "-j" :: n :: l -> jobs := int_of_string n; options l
    | "-t" :: n :: l -> limit := float_of_string n; options l
    | "-w" :: d :: l -> dir := d; options l
    | "-n" :: n :: l -> show := int_of_string n; options l
    | l -> l
  in
  match options (List.tl (Array.to_list Sys.argv)) with
  | reference :: port :: rest ->
      let rec split acc = function "--" :: l -> List.rev acc, l | a :: l -> split (a :: acc) l | [] -> prerr_endline "no files"; exit 2 in
      let args, files = split [] rest in
      let files = if files = [ "-" ] then In_channel.input_lines stdin else files in
      if not (Sys.file_exists !dir) then Sys.mkdir !dir 0o755;
      let files = Array.of_list files in
      let n = Array.length files in
      (* Each worker takes every so many-th file and writes its results to a file. *)
      let pids =
        List.init !jobs (fun w ->
            flush_all ();
            match Unix.fork () with
            | 0 ->
                Out_channel.with_open_bin (Filename.concat !dir (Printf.sprintf "worker%d" w)) (fun oc ->
                    let i = ref w in
                    while !i < n do
                      output_string oc (one !i reference port args files.(!i) ^ "\n");
                      flush oc;
                      i := !i + !jobs
                    done);
                Unix._exit 0
            | pid -> pid)
      in
      List.iter (fun p -> ignore (Unix.waitpid [] p)) pids;
      let count = Hashtbl.create 10 in
      let add k x = Hashtbl.replace count k (x +. try Hashtbl.find count k with Not_found -> 0.) in
      let shown = ref 0 in
      let worst = ref (0., "") in
      List.iter
        (fun w ->
          List.iteri
            (fun k l ->
              match String.split_on_char '\t' l with
              | [ v; ta; tb; f; d ] ->
                  let ta = float_of_string ta and tb = float_of_string tb in
                  add v 1.;
                  if v = "same" || v = "differ" then begin
                    add "time reference" ta;
                    add "time port" tb;
                    if ta > 1. then (add "long" 1.; add "long reference" ta; add "long port" tb);
                    if tb /. (ta +. 0.01) > fst !worst then worst := tb /. (ta +. 0.01), Printf.sprintf "%s (%.2f s, port %.2f s)" f ta tb
                  end;
                  if v <> "same" && v <> "both" && !shown < !show then (incr shown; Printf.printf "%s: %s %s [%d]\n" v f d ((k * !jobs) + w))
              | _ -> ())
            (String.split_on_char '\n' (read (Filename.concat !dir (Printf.sprintf "worker%d" w)))))
        (List.init !jobs Fun.id);
      let get k = try Hashtbl.find count k with Not_found -> 0. in
      Printf.printf "%d inputs: %.0f the same, %.0f differ; did not end in %.0f s: %.0f with both, %.0f only with the reference, %.0f only with the port\n" n (get "same") (get "differ") !limit (get "both") (get "ref") (get "port");
      Printf.printf "processor time where both ended: reference %.2f s, port %.2f s; slowest in proportion: %s\n" (get "time reference") (get "time port") (snd !worst);
      if get "long" > 0. then Printf.printf "%.0f of them took the reference more than a second: reference %.2f s, port %.2f s\n" (get "long") (get "long reference") (get "long port");
      exit (if get "differ" +. get "ref" +. get "port" > 0. then 1 else 0)
  | _ -> prerr_endline "compare [-j JOBS] [-t SECONDS] [-w DIR] REFERENCE PORT ARGUMENTS... -- FILES..."; exit 2
