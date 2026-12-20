<h1>
  <p align="center">
    <img src="https://cdn.modrinth.com/data/cached_images/6e79402d555b39e8ffa2d181250f00cde67eb74a.png" alt="logo" width="300" height="300" title="Logo made by me =)"/>
    <p align="center" style="font-weight: bold">Create: Hydraulic Coupling</p>
  </p>
</h1>

Since I play Create: Aeronautics, I've always thought it was annoying that there were no block to smooth the rotation speed of networks, everytime I had a sublevel hanging on a rope winch, it was moving abruptly, causing it to jiggle. But this is past now !

<h2><p align="center">Blocks</p></h2>
<h3>
  <p align="center">The Hydraulic Coupler</p>
  <p align="center">
    <img src="https://cdn.modrinth.com/data/cached_images/af2aa12ebf41706ea0e95728827ad272cd28aeaf.png" alt="hydraucoupler block" width="200" height="200"/>
  </p>
</h3>

This is the core of the mod. This block has several functionalities:
- Smooths the output to the input, configurable on the block
- Decouples output when the output network is overstressed, avoiding the whole network from falling
- Decouples when a source forces the output to rotate in the other way from the input (stress units are hence not cumulated anymore)
- When sources are rotating the right way, the sources on the output network are added over the ones that are provided by the main network, but the stress units provided by the sources on the output network **do not** come back to the input network !

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/a8af7ad3677a1b680fbbc8b47d07889dffbeb617.png" alt="craft"/>
</p>

The block is configurable.
- 4 curves/ramp types:
    - Linear
    - Ease-in (Quadratic)
    - Ease-out (first order)
    - Ease-in-out (simple black magic)
- Ramp time (How long will it take to reach the input speed ?)

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/5f2fac1a10a1b34638178f70516059b8e6b7f752.png" alt="ramp curves" width="450"/>
  <img src="https://cdn.modrinth.com/data/cached_images/bd8d215bfc0f947fe80f63d5b7c71350dbde72b6.png" alt="ramp time" width="450"/>
</p>

## Credits

- Code, logo and 3D model: [VELD-Dev](https://github.com/VELD-Dev/)