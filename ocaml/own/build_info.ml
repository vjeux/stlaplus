(* What dune's build information says as long as the program has not been installed: no version. *)

module V1 = struct
  module Version = struct
    let to_string (x : string) = x
  end

  let version () : string option = None
end
