# Architecture documentation

Diagrams of the payment gateway, following the [C4 model](https://c4model.com/): each one zooms
further in than the last.

| Document | Question it answers |
|---|---|
| [Container diagram](container-diagram.md) | What runs where, and how do the pieces talk to each other? |
| [Component diagram](component-diagram.md) | What is inside the gateway application, and what does each part do? |
| [Sequence diagrams](sequence-diagrams.md) | What happens, step by step, for each request and outcome? |

The diagrams are written in [Mermaid](https://mermaid.js.org/), so they render on GitHub and in
IntelliJ's Markdown preview, and they can be reviewed in a diff like code.
