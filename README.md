This project implements a Shamir’s Secret Sharing reconstruction algorithm.
Given a set of shares in JSON format, the program reconstructs the hidden secret using polynomial interpolation.
	•	n → Total number of shares provided
	•	k → Minimum number of shares required to reconstruct the secret
	•	Each share contains:
	•	base → The numeric base in which the share is expressed
	•	value → The share’s value in that base


⸻

How It Works
	1.	Parse the JSON file.
	2.	Convert each share’s value from its base to decimal.
	3.	Apply Lagrange Interpolation using the first k shares.
	4.	The constant term of the polynomial is the secret.

Running the Program
1 javac SolveSecret.java
2 java SolveSecret < testcase1.json
java SolveSecret < testcase2.json


Requirements
	•	Java 8 or above
	•	Any IDE (IntelliJ IDEA, Eclipse, VS Code) or CLI

⸻
