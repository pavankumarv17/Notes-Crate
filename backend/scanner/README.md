# Optional malware-scanning service

The current Android upload flow submits files to a private bucket and marks metadata `pending`; moderators must approve before resources are visible. This starter repository does **not** claim that malware scanning is active. Before public launch, deploy a trusted server-side scanner (for example, ClamAV in an isolated private service), scan every uploaded object before approval, and keep all service-role credentials on the server only. Never put a service-role key in the Android app or GitHub client build.
